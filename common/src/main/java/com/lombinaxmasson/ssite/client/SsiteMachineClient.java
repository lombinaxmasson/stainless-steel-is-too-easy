package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.AodTier;
import com.lombinaxmasson.ssite.machine.VarFurnaceCore;
import com.lombinaxmasson.ssite.machine.FluidizedBedCore;
import com.lombinaxmasson.ssite.machine.FuelReactorCore;
import com.lombinaxmasson.ssite.machine.AirReactorCore;
import com.lombinaxmasson.ssite.machine.HeatTransportMachines;
import com.lombinaxmasson.ssite.machine.IrradiationReactorCore;
import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.lombinaxmasson.ssite.machine.WindTurbineCore;
import com.lombinaxmasson.ssite.machine.runtime.MachineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.ServiceLoader;

/** Dispatches OBJ renderers for the addon's machine block entities. */
public final class SsiteMachineClient implements BlockEntityRenderer<MachineBlockEntity> {
    private static final Map<String, BlockEntityRenderer<BlockEntity>> RENDERERS = renderers();

    public SsiteMachineClient(BlockEntityRendererProvider.Context context) {}

    @Override
    public void render(MachineBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer,
                       int light, int overlay) {
        BlockEntityRenderer<BlockEntity> delegate = RENDERERS.get(entity.machineType());
        if (delegate != null) delegate.render(entity, partialTick, pose, buffer, light, overlay);
    }

    @Override
    public boolean shouldRender(MachineBlockEntity entity, Vec3 camera) {
        BlockEntityRenderer<BlockEntity> delegate = RENDERERS.get(entity.machineType());
        return delegate != null && (!WindTurbineCore.MACHINE_TYPE.equals(entity.machineType())
                || delegate.shouldRender(entity, camera));
    }

    @Override
    public boolean shouldRenderOffScreen(MachineBlockEntity entity) {
        BlockEntityRenderer<BlockEntity> delegate = RENDERERS.get(entity.machineType());
        return delegate != null && delegate.shouldRenderOffScreen(entity);
    }

    public AABB getRenderBoundingBox(MachineBlockEntity entity) {
        AABB bounds = MachineRenderBounds.of(entity, null);
        return bounds == null ? new AABB(entity.getBlockPos()) : bounds;
    }

    private static Map<String, BlockEntityRenderer<BlockEntity>> renderers() {
        MeshSink sink = ServiceLoader.load(MeshSink.class).findFirst()
                .orElseThrow(() -> new IllegalStateException("ssite: no MeshSink service for this loader"));
        LogUtils.getLogger().info("[ssite] OBJ machine renderer using {}", sink.getClass().getName());
        Map<String, BlockEntityRenderer<BlockEntity>> renderers = new HashMap<>();
        var furnace = new SmallFurnaceRenderer(sink);
        for (AodTier tier : AodTier.values()) {
            renderers.put(tier.machineType(), furnace);
            renderers.put(tier.largeMachineType(), furnace);
        }
        renderers.put(VarFurnaceCore.MACHINE_TYPE, furnace);
        renderers.put(FluidizedBedCore.MACHINE_TYPE, new FluidizedBedRenderer(sink));
        var heatTransport = new HeatTransportRenderer(sink);
        renderers.put(HeatTransportMachines.DUCT, heatTransport);
        renderers.put(HeatTransportMachines.PLATE, heatTransport);
        renderers.put(IrradiationReactorCore.MACHINE_TYPE, new IrradiationReactorRenderer(sink));
        var processReactor = new LargeProcessReactorRenderer(sink);
        for (ReactorTier tier : ReactorTier.values()) renderers.put(tier.type(), processReactor);
        var chemicalLooping = new ChemicalLoopingRenderer(sink);
        renderers.put(FuelReactorCore.MACHINE_TYPE, chemicalLooping);
        renderers.put(AirReactorCore.MACHINE_TYPE, chemicalLooping);
        renderers.put(WindTurbineCore.MACHINE_TYPE, new WindTurbineRenderer(sink));
        return Map.copyOf(renderers);
    }
}
