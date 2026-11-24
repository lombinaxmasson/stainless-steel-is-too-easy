package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.runtime.PlatformMachineMenus;
import com.lombinaxmasson.ssite.machine.runtime.PlatformMachineRegistration;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = SsiteAddon.MOD_ID, value = Dist.CLIENT)
public final class MachineClientEvents {
    private MachineClientEvents() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(PlatformMachineMenus.TYPE.get(), MachineScreen::create);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var type : PlatformMachineRegistration.types())
            event.registerBlockEntityRenderer(type, SsiteMachineClient::new);
    }
}
