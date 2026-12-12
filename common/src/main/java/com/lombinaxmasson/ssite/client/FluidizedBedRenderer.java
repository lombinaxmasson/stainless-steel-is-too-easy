package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.FluidizedBedCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.lombinaxmasson.ssite.machine.runtime.MachineClientView;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Independent combustion tower and rear outlet, rendered from the front control panel. */
public final class FluidizedBedRenderer implements BlockEntityRenderer<BlockEntity> {
    public static final String MODEL = "/assets/ssite/obj/fluidized_bed_combustor.obj";
    private static final ResourceLocation TEXTURE = ResourceLocation.tryBuild("ssite", "textures/machine/fluidized_bed_combustor.png");

    enum Batch { TOWER }

    private static final class Assets {
        private static final ObjMesh MESH = ObjMesh.load(MODEL);
        private static final ObjVboMesh<Batch> VBO = new ObjVboMesh<>(Batch.class, MESH, FluidizedBedRenderer::batch);
    }

    private final MeshSink sink;

    public FluidizedBedRenderer(MeshSink sink) { this.sink = sink; }

    @Override public void render(BlockEntity entity, float tick, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (!(entity instanceof MachineClientView view)
                || !FluidizedBedCore.MACHINE_TYPE.equals(view.machineType())
                || !view.getBoolean("structure.formed") || entity.getLevel() == null) return;
        Direction facing = entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        int packedLight = LevelRenderer.getLightColor(entity.getLevel(), entity.getBlockPos().relative(facing));
        pose.pushPose();
        try {
            transform(pose, facing);
            if (Assets.VBO.draw(buffers, TEXTURE, draw -> draw.batch(Batch.TOWER, pose, packedLight, 0xFFFFFF)))
                return;

            VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutout(TEXTURE));
            for (var group : Assets.MESH.groups()) sink.drawGroup(pose, vertices, group, packedLight);
        } finally {
            pose.popPose();
        }
    }

    static Batch batch(String group) {
        return Batch.TOWER;
    }

    static void transform(PoseStack pose, Direction facing) {
        float yaw = switch (facing) { case EAST -> 90; case SOUTH -> 180; case WEST -> 270; default -> 0; };
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.translate(-.5, 0, -.5);
        // Original art coordinates map to the controller's right/up/back frame.
        pose.translate(.5, 0, 2.5);
    }

    @Override public boolean shouldRenderOffScreen(BlockEntity entity) { return true; }
}
