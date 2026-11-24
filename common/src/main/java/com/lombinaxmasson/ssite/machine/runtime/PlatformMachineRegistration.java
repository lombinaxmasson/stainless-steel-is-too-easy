package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
//? if >=1.21.1 {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
*///?} else {
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
//?}

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;

public final class PlatformMachineRegistration {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, SsiteAddon.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, SsiteAddon.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SsiteAddon.MOD_ID);
    private static final List<Supplier<BlockEntityType<MachineBlockEntity>>> TYPES = new ArrayList<>();

    private PlatformMachineRegistration() {}

    public static void register(IEventBus bus) {
        var groups = new LinkedHashMap<String, List<Supplier<MachineBlock>>>();
        for (MachineDefinition definition : SsiteMachines.machineDefinitions()) {
            String path = definition.casing().id();
            var block = MachineStructure.registerController(definition,
                    () -> new MachineBlock(definition, MachineStructure.hasLayout(definition),
                            BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                                    .strength(5.0F, 5.0F).requiresCorrectToolForDrops()),
                    BLOCKS::register);
            ITEMS.register(path, () -> new BlockItem(block.get(), new Item.Properties().stacksTo(16)));
            groups.computeIfAbsent(definition.blockEntityPath(), key -> new ArrayList<>()).add(block);
        }
        groups.forEach((path, blocks) -> TYPES.add(ENTITIES.register(path, () -> {
            Block[] valid = blocks.stream().map(Supplier::get).toArray(Block[]::new);
            // Loading and ordinary placement select the same controller class from the block.
            var type = BlockEntityType.Builder.of(
                    (pos, state) -> ((MachineBlock) state.getBlock()).newBlockEntity(pos, state), valid).build(null);
            for (var block : blocks) block.get().setBeType(() -> type);
            return type;
        })));
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
//? if >=1.21.1 {
/*        bus.addListener(PlatformMachineRegistration::registerCapabilities);
*///?}
    }

    public static List<BlockEntityType<MachineBlockEntity>> types() {
        return TYPES.stream().map(Supplier::get).toList();
    }

//? if >=1.21.1 {
/*    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (var type : types()) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type, MachineBlockEntity::itemCapability);
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, type, MachineBlockEntity::fluidCapability);
        }
    }
*///?}
}
