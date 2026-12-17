package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.MoltenPool;
import com.lombinaxmasson.ssite.machine.runtime.PlatformMachineMenus;
import com.lombinaxmasson.ssite.machine.runtime.PlatformMachineRegistration;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = SsiteAddon.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MachineClientEvents {
    private static final ResourceLocation LID = ResourceLocation.tryBuild(SsiteAddon.MOD_ID, MoltenPool.LID_PART);
    private static final ResourceLocation HIDDEN_LID =
            ResourceLocation.tryBuild(SsiteAddon.MOD_ID, "block/machine/hidden/" + MoltenPool.LID_PART);

    private MachineClientEvents() {}

    // Forge loads gt6ce:shared_inventory after mod_resources. Its generated cube
    // would cover the animated lid drawn by the small AOD and VAR controllers.
    @SubscribeEvent
    public static void registerLidModel(ModelEvent.RegisterAdditional event) {
        event.register(HIDDEN_LID);
    }

    @SubscribeEvent
    public static void bakeLid(ModelEvent.ModifyBakingResult event) {
        var hidden = event.getModels().get(HIDDEN_LID);
        if (hidden == null) throw new IllegalStateException("Missing small furnace lid model " + HIDDEN_LID);
        var lid = BuiltInRegistries.BLOCK.getOptional(LID).orElseThrow();
        for (var state : lid.getStateDefinition().getPossibleStates()) {
            event.getModels().put(BlockModelShaper.stateToModelLocation(LID, state), hidden);
        }
    }

    @SubscribeEvent
    public static void registerScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(PlatformMachineMenus.TYPE.get(), MachineScreen::create));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var type : PlatformMachineRegistration.types())
            event.registerBlockEntityRenderer(type, SsiteMachineClient::new);
    }
}
