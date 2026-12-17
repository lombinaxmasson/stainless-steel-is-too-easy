package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.AodTier;
import com.lombinaxmasson.ssite.machine.LargeAodStructure;
import com.lombinaxmasson.ssite.machine.MoltenPool;
import com.lombinaxmasson.ssite.machine.VarFurnaceCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.lombinaxmasson.ssite.machine.runtime.MachineClientView;
import gregtech.api.addon.platform.PartClientView;
import gregtech.api.material.GTMaterial;
import gregtech.client.CrucibleContentIcons;
import gregtech.client.CrucibleRenderSprites;
import gregtech.client.MaterialFluidVisuals;
import gregtech.engine.material.GTMaterialRegistry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws small AOD/VAR models and the formed large AOD. The lid's synced {@code open}
 * flag drives animation; an incomplete large AOD keeps its ordinary baked block models.
 * The pool surface comes from synced fill/material/phase values, not the baked bath geometry.
 */
public final class SmallFurnaceRenderer implements BlockEntityRenderer<BlockEntity> {
    private static final String LARGE_AOD_MESH = "/assets/ssite/obj/large_aod.obj";
    private static final float LID_PIVOT_X = 0.5F;
    private static final float LID_PIVOT_Y = 1.16F;
    private static final float LID_PIVOT_Z = 0.86F;
    /** Ticks for a full open or close motion. */
    private static final double ANIMATION_TICKS = 12.0D;

    /** Inner lining profiles as (height, horizontal scale) pairs in block units. */
    private static final float[] AOD_LINING = {.20F, .32F, .87F, .30F, 1.074F, .277F};
    private static final float[] VAR_LINING = {.20F, .32F, .87F, .30F, 1.02F, .28F};
    private static final float[] LARGE_LINING = {.52F, 1.25F, 1.20F, 1.49F, 3.50F, 1.34F, 4.22F, .91F};
    private static final float SMALL_FLOOR_Y = .21F;
    private static final float SMALL_RIM_Y = .94F;
    private static final float LARGE_FLOOR_Y = .54F;
    private static final float LARGE_RIM_Y = 4.20F;
    // The small AOD cuts half of each half-width off the corners of a square.
    private static final float[][] AOD_SURFACE = {
            {1, .5F}, {.5F, 1}, {-.5F, 1}, {-1, .5F},
            {-1, -.5F}, {-.5F, -1}, {.5F, -1}, {1, -.5F}
    };
    private static final float[][] ROUND_SURFACE = roundSurface();

    private static final class LargeAodVbo {
        private static final ObjVboMesh<LargeAodBatch> MESH =
                new ObjVboMesh<>(LargeAodBatch.class, ObjMesh.load(LARGE_AOD_MESH), SmallFurnaceRenderer::largeAodBatch);
    }

    private final MeshSink sink;
    private final Map<BlockEntity, Animation> animations = new WeakHashMap<>();

    public SmallFurnaceRenderer(MeshSink sink) {
        this.sink = sink;
    }

    @Override
    public void render(BlockEntity blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource buffers,
                       int packedLight, int packedOverlay) {
        if (!(blockEntity instanceof MachineClientView view)) return;
        FurnaceModel model = FurnaceModel.of(view.machineType());
        if (model == null) return;
        boolean large = model.kind() == Kind.LARGE_AOD;
        if (large && !view.getBoolean("structure.formed")) {
            animations.remove(blockEntity);
            return;
        }
        Level level = blockEntity.getLevel();
        if (level == null) return;
        ObjMesh mesh = ObjMesh.load(model.mesh());
        if (mesh.groups().isEmpty()) return;

        Direction facing = blockEntity.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        // All furnace controllers are opaque, including the small AOD and VAR. Sample
        // the exposed front so the vessel receives the surrounding sky and block light.
        int light = LevelRenderer.getLightColor(level, blockEntity.getBlockPos().relative(facing));
        BlockPos lidPos = large
                ? LargeAodStructure.world(blockEntity.getBlockPos(), facing, 0, 3, 2)
                : blockEntity.getBlockPos().above();
        BlockEntity lidEntity = level.getBlockEntity(lidPos);
        boolean open = !(lidEntity instanceof PartClientView part) || part.getBoolean("open");
        float progress = animations.computeIfAbsent(blockEntity, ignored -> new Animation())
                .advance(level.getGameTime() + partialTick, open);

        poseStack.pushPose();
        try {
            poseStack.translate(0.5D, 0.0D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw(facing)));
            poseStack.translate(-0.5D, 0.0D, -0.5D);
            boolean vbo = false;
            if (large) {
                poseStack.translate(0, -1, 2);
                vbo = LargeAodVbo.MESH.draw(buffers, model.texture(),
                        sink -> drawLargeAodVbo(sink, poseStack, progress, light));
            }

            if (!vbo) {
                VertexConsumer buffer = buffers.getBuffer(RenderType.entityCutout(model.texture()));
                for (ObjMesh.Group group : mesh.groups()) {
                    // The bath is drawn from live pool data, not from the baked model.
                    if ("bath".equals(group.name())) continue;
                    poseStack.pushPose();
                    try {
                        poseGroup(poseStack, group.name(), model.kind(), progress);
                        sink.drawGroup(poseStack, buffer, group, light);
                    } finally {
                        poseStack.popPose();
                    }
                }
            }
            drawSurface(blockEntity, view, model.kind(), poseStack, buffers, level, light);
        } finally {
            poseStack.popPose();
        }
    }

    /** Draws the synced top layer at its fill height, like the GT6 crucible surface. */
    private void drawSurface(BlockEntity blockEntity, MachineClientView view, Kind kind,
                             PoseStack poseStack, MultiBufferSource buffers, Level level, int packedLight) {
        int fill = view.getInt(MoltenPool.K_SURFACE_FILL);
        String layer = view.getString(MoltenPool.K_SURFACE_MATERIAL);
        if (fill <= 0 || layer.isEmpty()) return;
        GTMaterial material = GTMaterialRegistry.get(layer);
        if (material == null || !material.isValid()) return;

        boolean molten = view.getBoolean(MoltenPool.K_SURFACE_MOLTEN);
        float floor = kind == Kind.LARGE_AOD ? LARGE_FLOOR_Y : SMALL_FLOOR_Y;
        float rim = kind == Kind.LARGE_AOD ? LARGE_RIM_Y : SMALL_RIM_Y;
        float y = floor + (rim - floor) * fill / 255.0F;
        BlockPos surface = blockEntity.getBlockPos().above(Math.max(1, (int) Math.ceil(y)));

        ResourceLocation texture;
        int tint;
        int light = packedLight;
        if (molten) {
            MaterialFluidVisuals.Appearance appearance = CrucibleContentIcons.moltenAppearance(material);
            texture = appearance.baseTexture();
            tint = CrucibleContentIcons.surfaceTint(material, appearance, level, surface);
            light = CrucibleContentIcons.surfaceLight(level, surface, view.getLong(MoltenPool.K_TEMP), packedLight);
        } else {
            texture = CrucibleContentIcons.solidGrayBase();
            tint = CrucibleContentIcons.solidGrayTint();
        }
        TextureAtlasSprite sprite = CrucibleRenderSprites.resolve(texture);
        drawDisc(kind, poseStack, buffers.getBuffer(RenderType.solid()), y,
                sprite.getU0(), sprite.getU1(), sprite.getV0(), sprite.getV1(), light, tint & 0xFFFFFF);
    }

    private static float[][] roundSurface() {
        float[][] points = new float[12][2];
        for (int i = 0; i < points.length; i++) {
            double angle = (2 * i + 1) * Math.PI / points.length;
            points[i][0] = (float) Math.cos(angle);
            points[i][1] = (float) Math.sin(angle);
        }
        return points;
    }

    /** Use the same normalized outline for the top material and its texture coordinates. */
    void drawDisc(Kind kind, PoseStack poseStack, VertexConsumer buffer, float y,
                  float u0, float u1, float v0, float v1, int packedLight, int rgb) {
        float[][] points = kind == Kind.AOD ? AOD_SURFACE : ROUND_SURFACE;
        float radius = radiusAt(kind, y);
        for (int i = 0; i < points.length; i++) {
            float[] a = points[i];
            float[] b = points[(i + 1) % points.length];
            // Centre, next, current: +Y winding, so the default cull keeps the top visible.
            // Blaze3D reads QUADS as (0,1,2), (2,3,0); the repeated last corner is degenerate.
            vertex(poseStack, buffer, .5F, y, .5F, u0 + (u1 - u0) * .5F, v0 + (v1 - v0) * .5F,
                    packedLight, rgb);
            vertex(poseStack, buffer, .5F + b[0] * radius, y, .5F + b[1] * radius,
                    u0 + (u1 - u0) * (.5F + b[0] * .5F), v0 + (v1 - v0) * (.5F + b[1] * .5F), packedLight, rgb);
            float au = u0 + (u1 - u0) * (.5F + a[0] * .5F);
            float av = v0 + (v1 - v0) * (.5F + a[1] * .5F);
            vertex(poseStack, buffer, .5F + a[0] * radius, y, .5F + a[1] * radius, au, av, packedLight, rgb);
            vertex(poseStack, buffer, .5F + a[0] * radius, y, .5F + a[1] * radius, au, av, packedLight, rgb);
        }
    }

    private void vertex(PoseStack poseStack, VertexConsumer buffer, float x, float y, float z,
                        float u, float v, int packedLight, int rgb) {
        PoseStack.Pose pose = poseStack.last();
        Vector3f point = pose.pose().transformPosition(new Vector3f(x, y, z));
        Vector3f normal = pose.normal().transform(new Vector3f(0, 1, 0)).normalize();
        sink.vertex(buffer, point.x, point.y, point.z, u, v, normal.x, normal.y, normal.z, packedLight, rgb);
    }

    /** Radius of the lining at {@code y}, plus a small overlap so the surface meets the wall. */
    private static float radiusAt(Kind kind, float y) {
        float[] lining = switch (kind) {
            case AOD -> AOD_LINING;
            case VAR -> VAR_LINING;
            case LARGE_AOD -> LARGE_LINING;
        };
        float radius = lining[1];
        for (int i = 0; i + 3 < lining.length; i += 2) {
            float y0 = lining[i], r0 = lining[i + 1], y1 = lining[i + 2], r1 = lining[i + 3];
            if (y <= y0) return r0 + (kind == Kind.LARGE_AOD ? .02F : .012F);
            if (y <= y1) {
                radius = r0 + (r1 - r0) * (y - y0) / (y1 - y0);
                break;
            }
            radius = r1;
        }
        return radius + (kind == Kind.LARGE_AOD ? .02F : .012F);
    }

    static LargeAodBatch largeAodBatch(String group) {
        return switch (group) {
            case "lid" -> LargeAodBatch.LID;
            case "bath" -> LargeAodBatch.BATH;
            default -> LargeAodBatch.BODY;
        };
    }

    static void drawLargeAodVbo(ObjVboMesh.Draw<LargeAodBatch> sink, PoseStack poseStack, float progress,
                                int light) {
        sink.batch(LargeAodBatch.BODY, poseStack, light, 0xFFFFFF);
        poseStack.pushPose();
        try {
            poseGroup(poseStack, "lid", Kind.LARGE_AOD, progress);
            sink.batch(LargeAodBatch.LID, poseStack, light, 0xFFFFFF);
        } finally {
            poseStack.popPose();
        }
    }

    /** The OBJ front is -Z, which is the north-facing blockstate rotation of 0 degrees. */
    private static float yaw(Direction facing) {
        return switch (facing) {
            case EAST -> 90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 270.0F;
            default -> 0.0F;
        };
    }

    static void poseGroup(PoseStack poseStack, String group, Kind kind, float progress) {
        if ("lid".equals(group)) {
            if (kind == Kind.LARGE_AOD) {
                poseStack.translate(.5, 5.1, 1.84);
                poseStack.mulPose(Axis.XP.rotationDegrees(progress * 105));
                poseStack.translate(-.5, -5.1, -1.84);
                return;
            }
            poseStack.translate(LID_PIVOT_X, LID_PIVOT_Y, LID_PIVOT_Z);
            poseStack.mulPose(Axis.XP.rotationDegrees(lidAngle(kind, progress)));
            poseStack.translate(-LID_PIVOT_X, -LID_PIVOT_Y, -LID_PIVOT_Z);
            return;
        }
        if (kind != Kind.VAR) return;
        float lift = Math.min(1.0F, progress / 0.3F) * 0.3F;
        float slide = clamp((progress - 0.3F) / 0.3F);
        float shiftX = 0.32F * slide;
        float shiftZ = -0.32F * slide;
        switch (group) {
            case "electrode" -> poseStack.translate(shiftX, lift, shiftZ);
            case "suspension" -> {
                float scale = (0.33F - lift) / 0.33F;
                poseStack.translate(shiftX, 1.94F * (1.0F - scale), shiftZ);
                poseStack.scale(1.0F, scale, 1.0F);
            }
            case "carriage" -> {
                float scale = (0.41F + shiftZ) / 0.41F;
                poseStack.translate(shiftX, 0.0F, 0.14F * (1.0F - scale));
                poseStack.scale(1.0F, 1.0F, scale);
            }
            default -> {
            }
        }
    }

    private static float lidAngle(Kind kind, float progress) {
        if (kind == Kind.AOD) return progress * 90.0F;
        return clamp((progress - 0.6F) / 0.4F) * 90.0F;
    }

    private static float clamp(float value) {
        return value < 0.0F ? 0.0F : Math.min(value, 1.0F);
    }

    enum Kind {
        AOD, VAR, LARGE_AOD
    }

    enum LargeAodBatch {
        BODY, BATH, LID
    }

    private record FurnaceModel(Kind kind, String mesh, ResourceLocation texture) {
        private static FurnaceModel of(String machineType) {
            AodTier large = LargeAodStructure.tier(machineType);
            if (large != null) return new FurnaceModel(Kind.LARGE_AOD, LARGE_AOD_MESH,
                    texture("large_aod/" + large.suffix()));
            if (VarFurnaceCore.MACHINE_TYPE.equals(machineType)) {
                return new FurnaceModel(Kind.VAR, "/assets/ssite/obj/var.obj", texture("var"));
            }
            AodTier tier = AodTier.byMachineType(machineType);
            if (tier == null) return null;
            return new FurnaceModel(Kind.AOD, "/assets/ssite/obj/aod.obj", texture("aod/" + tier.suffix()));
        }

        private static ResourceLocation texture(String path) {
            return ResourceLocation.tryBuild("ssite", "textures/machine/" + path + ".png");
        }
    }

    @Override public boolean shouldRenderOffScreen(BlockEntity entity) {
        return entity instanceof MachineClientView view && LargeAodStructure.tier(view.machineType()) != null;
    }

    /** Client-only easing state; a machine loaded for the first time snaps to its current pose. */
    private static final class Animation {
        private double last = Double.NaN;
        private float progress;

        float advance(double now, boolean open) {
            float target = open ? 1.0F : 0.0F;
            if (Double.isNaN(last)) {
                last = now;
                progress = target;
                return progress;
            }
            double delta = now - last;
            last = now;
            if (delta < 0.0D || delta > 20.0D) delta = 0.0D;
            float step = (float) (delta / ANIMATION_TICKS);
            progress = progress < target ? Math.min(target, progress + step)
                    : Math.max(target, progress - step);
            return progress;
        }
    }
}
