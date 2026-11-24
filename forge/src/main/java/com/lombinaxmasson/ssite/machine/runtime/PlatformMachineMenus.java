package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.SsiteAddon;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.function.Supplier;

public final class PlatformMachineMenus {
    private static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(ForgeRegistries.MENU_TYPES, SsiteAddon.MOD_ID);
    public static final Supplier<MenuType<MachineMenu>> TYPE =
            MENUS.register("machine", () -> IForgeMenuType.create(MachineMenu::new));

    private PlatformMachineMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
