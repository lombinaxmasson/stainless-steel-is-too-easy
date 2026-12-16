package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.ExoticProcessCore;
import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.lombinaxmasson.ssite.machine.runtime.MachineClientView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;

/** A formed vessel uses the OBJ with a separate, pressure-driven needle. */
public final class LargeProcessReactorRenderer implements BlockEntityRenderer<BlockEntity> {
    private static final String MODEL = "/assets/ssite/obj/large_process_reactor.obj";
    private static final ResourceLocation TEXTURE =
            ResourceLocation.tryBuild("ssite", "textures/machine/large_process_reactor.png");
    private static final String NEEDLE = "pressure_needle";
    private static final String FLUID_COUPLER = "fluid_in_coupler";
    // The host's fluid pipes, including the addon materials, all use this block entity type.
    private static final ResourceLocation FLUID_PIPE = ResourceLocation.tryBuild("gt6ce", "fluid_pipe");
    // The art manifest defines the pivot, neutral position and sweep in OBJ coordinates.
    private static final double PIVOT_X = 1.5D, PIVOT_Y = 2.52D;
    private static final long MAX_PA = 4_000_000L;
    private static final float SWEEP = 250F;

    private enum Batch { VESSEL, BANDS, NEEDLE, COUPLER }

    private static final class Assets {
        private static final ObjMesh MESH = ObjMesh.load(MODEL);
        private static final ObjVboMesh<Batch> VBO = new ObjVboMesh<>(Batch.class, MESH, LargeProcessReactorRenderer::batch);
    }

    private final MeshSink sink;

    public LargeProcessReactorRenderer(MeshSink sink) {
        this.sink = sink;
    }

    @Override
    public void render(BlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        if (!(entity instanceof MachineClientView view)
                || !view.getBoolean("structure.formed") || entity.getLevel() == null) return;
        ReactorTier tier = ReactorTier.of(view.machineType());
        if (tier == null) return;
        int bandColor = switch (tier) {
            case IV -> 0xFFFFFF;
            case LUV -> 0xEB98FF;
            case ZPM -> 0xFF6969;
            case UV -> 0x70FFE0;
        };
        Direction facing = entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        int packedLight = LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos().relative(facing));
        float angle = needleAngle(view.getLong(ExoticProcessCore.K_PRESSURE));
        boolean connectedFluidInlet = connectedFluidInlet(entity, facing);
        pose.pushPose();
        try {
            transform(pose, facing);
            if (Assets.VBO.draw(buffers, TEXTURE, draw -> {
                draw.batch(Batch.VESSEL, pose, packedLight, 0xFFFFFF);
                draw.batch(Batch.BANDS, pose, packedLight, bandColor);
                if (connectedFluidInlet) draw.batch(Batch.COUPLER, pose, packedLight, 0xFFFFFF);
                pose.pushPose();
                try {
                    rotateNeedle(pose, angle);
                    draw.batch(Batch.NEEDLE, pose, packedLight, 0xFFFFFF);
                } finally {
                    pose.popPose();
                }
            })) return;

            var vertices = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
            for (var group : Assets.MESH.groups()) {
                if (FLUID_COUPLER.equals(group.name()) && !connectedFluidInlet) continue;
                if (!NEEDLE.equals(group.name())) {
                    sink.drawGroup(pose, vertices, group, packedLight,
                            batch(group.name()) == Batch.BANDS ? bandColor : 0xFFFFFF);
                    continue;
                }
                pose.pushPose();
                try {
                    rotateNeedle(pose, angle);
                    sink.drawGroup(pose, vertices, group, packedLight);
                } finally {
                    pose.popPose();
                }
            }
        } finally {
            pose.popPose();
        }
    }

    private static Batch batch(String group) {
        return switch (group) {
            case "bands" -> Batch.BANDS;
            case NEEDLE -> Batch.NEEDLE;
            case FLUID_COUPLER -> Batch.COUPLER;
            default -> Batch.VESSEL;
        };
    }

    private static boolean connectedFluidInlet(BlockEntity entity, Direction facing) {
        var level = entity.getLevel();
        // Relative to the controller, (1, 2, 1) is the inlet and (1, 3, 1) is the pipe.
        BlockPos inletNeighbor = entity.getBlockPos().relative(facing.getClockWise())
                .relative(facing.getOpposite()).above(3);
        BlockEntity pipe = level.getBlockEntity(inletNeighbor);
        if (pipe == null || !FLUID_PIPE.equals(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(pipe.getType()))) return false;
        var state = pipe.getBlockState();
        return state.getBlock().getStateDefinition().getProperty("down") instanceof BooleanProperty down
                && state.getValue(down);
    }

    static float needleAngle(long pressurePa) {
        long clamped = Math.max(0L, Math.min(MAX_PA, pressurePa));
        return (clamped / (float) MAX_PA - 0.5F) * SWEEP;
    }

    private static void rotateNeedle(PoseStack pose, float angle) {
        pose.translate(PIVOT_X, PIVOT_Y, 0D);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.translate(-PIVOT_X, -PIVOT_Y, 0D);
    }

    static void transform(PoseStack pose, Direction facing) {
        float yaw = switch (facing) { case EAST -> 90F; case SOUTH -> 180F; case WEST -> 270F; default -> 0F; };
        pose.translate(0.5D, 0D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        // The controller is the art cell (1,1,0), facing out of the vessel along -Z.
        pose.translate(-1.5D, -1D, -0.5D);
    }

    static AABB bounds(BlockPos pos, Direction facing) {
        AABB local = switch (facing) {
            case EAST -> new AABB(-2, -1, -1, 1, 3, 2);
            case SOUTH -> new AABB(-1, -1, -2, 2, 3, 1);
            case WEST -> new AABB(0, -1, -1, 3, 3, 2);
            default -> new AABB(-1, -1, 0, 2, 3, 3);
        };
        return local.move(pos);
    }

    @Override
    public boolean shouldRenderOffScreen(BlockEntity entity) {
        return entity instanceof MachineClientView view && view.getBoolean("structure.formed");
    }
}
