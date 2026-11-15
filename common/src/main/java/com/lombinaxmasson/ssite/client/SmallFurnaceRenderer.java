package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.AodTier;
import com.lombinaxmasson.ssite.machine.LargeAodStructure;
import com.lombinaxmasson.ssite.machine.MoltenPool;
import com.lombinaxmasson.ssite.machine.VarFurnaceCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import gregtech.api.addon.platform.BehaviorMachineClientView;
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
import org.joml.Matrix3f;
import org.joml.Matrix4f;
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

    /** Inner lining profile as (y, radius) pairs, matching the generated vessel geometry. */
    private static final float[] SMALL_LINING = {.20F, .32F, .87F, .30F, 1.02F, .28F};
    private static final float[] LARGE_LINING = {.52F, 1.25F, 1.20F, 1.49F, 3.50F, 1.34F, 4.22F, .91F};
    private static final float SMALL_FLOOR_Y = .21F;
    private static final float SMALL_RIM_Y = .94F;
    private static final float LARGE_FLOOR_Y = .54F;
    private static final float LARGE_RIM_Y = 4.20F;
    /** The lining is a 12-sided prism; the surface uses the same rotation so it meets the wall. */
    private static final int SURFACE_SIDES = 12;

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
        if (!(blockEntity instanceof BehaviorMachineClientView view)) return;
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
                        draw(poseStack, buffer, group, light);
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
    private void drawSurface(BlockEntity blockEntity, BehaviorMachineClientView view, Kind kind,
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
        float radius = radiusAt(kind, y);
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
            texture = CrucibleContentIcons.SOLID_GRAY_BASE;
            tint = CrucibleContentIcons.solidGrayTint();
        }
        drawDisc(poseStack, buffers.getBuffer(RenderType.solid()),
                CrucibleRenderSprites.resolve(texture), y, radius, light, tint & 0xFFFFFF);
    }

    /** A flat 12-gon at the vessel centre; the top is +Y and the fan winds counter-clockwise. */
    private void drawDisc(PoseStack poseStack, VertexConsumer buffer, TextureAtlasSprite sprite,
                          float y, float radius, int packedLight, int rgb) {
        float u0 = sprite.getU0(), u1 = sprite.getU1(), v0 = sprite.getV0(), v1 = sprite.getV1();
        float scale = .5F / radius;
        float[][] points = new float[SURFACE_SIDES][2];
        for (int i = 0; i < SURFACE_SIDES; i++) {
            double angle = Math.PI / SURFACE_SIDES + i * 2 * Math.PI / SURFACE_SIDES;
            points[i][0] = .5F + (float) Math.cos(angle) * radius;
            points[i][1] = .5F + (float) Math.sin(angle) * radius;
        }
        for (int i = 0; i < SURFACE_SIDES; i++) {
            float[] a = points[i];
            float[] b = points[(i + 1) % SURFACE_SIDES];
            // Centre, next, current: +Y winding, so the default cull keeps the top visible.
            // Blaze3D reads QUADS as (0,1,2), (2,3,0); the repeated last corner is degenerate.
            vertex(poseStack, buffer, .5F, y, .5F, u0 + (u1 - u0) * .5F, v0 + (v1 - v0) * .5F,
                    packedLight, rgb);
            vertex(poseStack, buffer, b[0], y, b[1], u0 + (u1 - u0) * (.5F + (b[0] - .5F) * scale),
                    v0 + (v1 - v0) * (.5F + (b[1] - .5F) * scale), packedLight, rgb);
            float au = u0 + (u1 - u0) * (.5F + (a[0] - .5F) * scale);
            float av = v0 + (v1 - v0) * (.5F + (a[1] - .5F) * scale);
            vertex(poseStack, buffer, a[0], y, a[1], au, av, packedLight, rgb);
            vertex(poseStack, buffer, a[0], y, a[1], au, av, packedLight, rgb);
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
        float[] lining = kind == Kind.LARGE_AOD ? LARGE_LINING : SMALL_LINING;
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

    private static void poseGroup(PoseStack poseStack, String group, Kind kind, float progress) {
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

    private void draw(PoseStack poseStack, VertexConsumer buffer, ObjMesh.Group group, int packedLight) {
        PoseStack.Pose pose = poseStack.last();
        Matrix4f position = pose.pose();
        Matrix3f normal = pose.normal();
        Vector3f point = new Vector3f();
        Vector3f facing = new Vector3f();
        float[] data = group.triangles();
        for (int triangle = 0; triangle + 23 < data.length; triangle += 24) {
            // Blaze3D indexes QUADS as (0,1,2), (2,3,0). Emit A,B,C,C so the first
            // triangle is unchanged and the second has zero area. Raw A,B,C streams
            // make adjacent faces and even separate animation groups join together.
            for (int corner = 0; corner < 4; corner++) {
                int i = triangle + Math.min(corner, 2) * 8;
                point.set(data[i], data[i + 1], data[i + 2]);
                position.transformPosition(point);
                facing.set(data[i + 5], data[i + 6], data[i + 7]);
                normal.transform(facing);
                facing.normalize();
                sink.vertex(buffer, point.x, point.y, point.z, data[i + 3], data[i + 4],
                        facing.x, facing.y, facing.z, packedLight);
            }
        }
    }

    private enum Kind {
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
        return entity instanceof BehaviorMachineClientView view && LargeAodStructure.tier(view.machineType()) != null;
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
