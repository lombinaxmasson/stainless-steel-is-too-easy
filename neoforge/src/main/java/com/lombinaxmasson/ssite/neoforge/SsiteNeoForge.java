package com.lombinaxmasson.ssite.neoforge;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.runtime.PlatformMachineMenus;
import com.lombinaxmasson.ssite.machine.runtime.PlatformMachineRegistration;
import com.lombinaxmasson.ssite.neoforge.media.NeoForgeRecordItems;
import com.lombinaxmasson.ssite.media.RecordNetwork;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(SsiteAddon.MOD_ID)
public final class SsiteNeoForge {
    public SsiteNeoForge(IEventBus modEventBus) {
        SsiteAddon.register();
        PlatformMachineRegistration.register(modEventBus);
        PlatformMachineMenus.register(modEventBus);
        SsiteWorldgen.register(modEventBus);
        SsiteCreativeTab.register(modEventBus);
        SsiteItems.register(modEventBus);
        NeoForgeRecordItems.register(modEventBus);
        RecordNetwork.register(modEventBus);
    }
}
