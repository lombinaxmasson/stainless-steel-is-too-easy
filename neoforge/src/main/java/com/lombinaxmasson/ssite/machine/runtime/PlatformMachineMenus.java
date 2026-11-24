package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.SsiteAddon;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class PlatformMachineMenus {
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, SsiteAddon.MOD_ID);
    public static final Supplier<MenuType<MachineMenu>> TYPE =
            MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::new));

    private PlatformMachineMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
