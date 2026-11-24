package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.machine.LayoutPart;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineFace;
import gregtech.api.multiblock.CellMatch;
import gregtech.api.multiblock.LayoutCell;
import gregtech.api.multiblock.PortRule;
import gregtech.api.multiblock.StructureLayout;
import gregtech.api.multiblock.StructurePorts;
import gregtech.api.multiblock.StructureRole;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Offsets from the front controller at OBJ cell (1, 1, 0). */
public final class LargeProcessReactorStructure {
    public static final String MACHINE_TYPE = ExoticProcessCatalog.LARGE_REACTOR;
    public static final String CASING = MACHINE_TYPE + "_casing", ITEM_IN = MACHINE_TYPE + "_item_in",
            FLUID_IN = MACHINE_TYPE + "_fluid_in", ITEM_OUT = MACHINE_TYPE + "_item_out",
            FLUID_OUT = MACHINE_TYPE + "_fluid_out", EU_IN = MACHINE_TYPE + "_eu_in",
            KU_IN = MACHINE_TYPE + "_ku_in", HU_IN = MACHINE_TYPE + "_hu_in";
    public static final long HEAT_PER_TICK = 64, KU_PER_TICK = 16;
    private static final List<String> PARTS = List.of(CASING, ITEM_IN, FLUID_IN, ITEM_OUT, FLUID_OUT, EU_IN, KU_IN, HU_IN);

    private LargeProcessReactorStructure() {}

    public static boolean isPart(String name) { return PARTS.contains(name); }

    public static StructureLayout layout() {
        var layout = StructureLayout.builder(MACHINE_TYPE);
        var bottom = StructurePorts.builder().energyInput(PortRule.faces(MachineFace.BOTTOM)).build();
        for (int x = -1; x <= 1; x++) for (int z = 0; z <= 2; z++) {
            if (x == 0 && z == 1) layout.cell(x, -1, z, CellMatch.part(CASING), StructureRole.CASING);
            else add(layout, x, -1, z, HU_IN, StructureRole.ENERGY_INPUT, bottom);
        }
        for (int y = 0; y <= 2; y++) {
            if (y != 0) layout.cell(0, y, 0, CellMatch.part(CASING), StructureRole.CASING);
            layout.cell(-1, y, 1, CellMatch.part(y == 0 ? KU_IN : CASING), StructureRole.CASING);
            if (y != 2) layout.cell(0, y, 1, CellMatch.part(CASING), StructureRole.CASING);
            if (y != 0) layout.cell(0, y, 2, CellMatch.part(CASING), StructureRole.CASING);
        }
        add(layout, 0, 0, 2, EU_IN, StructureRole.ENERGY_INPUT,
                StructurePorts.builder().energyInput(PortRule.faces(MachineFace.BACK)).build());
        add(layout, 0, 2, 1, ITEM_IN, StructureRole.ITEM_FLUID_INPUT, StructurePorts.builder()
                .itemInput(PortRule.faces(MachineFace.TOP)).fluidInput(PortRule.NONE).build());
        add(layout, 1, 2, 1, FLUID_IN, StructureRole.FLUID_INPUT,
                StructurePorts.builder().fluidInput(PortRule.faces(MachineFace.TOP)).build());
        // GT6CE calls the clockwise side of the controller's facing LEFT.
        add(layout, 1, 0, 1, ITEM_OUT, StructureRole.ITEM_FLUID_OUTPUT, StructurePorts.builder()
                .itemOutput(PortRule.faces(MachineFace.LEFT)).fluidOutput(PortRule.NONE).build());
        add(layout, 1, 1, 1, FLUID_OUT, StructureRole.FLUID_OUTPUT,
                StructurePorts.builder().fluidOutput(PortRule.faces(MachineFace.LEFT)).build());
        return layout.build();
    }

    private static void add(StructureLayout.Builder layout, int x, int y, int z, String part,
                            StructureRole role, StructurePorts ports) {
        layout.cell(LayoutCell.at(x, y, z, CellMatch.part(part), role).withPorts(ports));
    }

    public static List<LayoutPart> parts() {
        return PARTS.stream().map(name -> {
            var part = LayoutPart.builder(name, "TungstenSteel").hardness(8)
                    .texture("block/machine/large_process_reactor/" + name.substring(MACHINE_TYPE.length() + 1));
            if (KU_IN.equals(name)) part.energyInput(EnergyInput.builder(EnergyType.KU, KU_PER_TICK)
                    .range(1, 128).faces(MachineFace.FRONT).capacity(256).build()).condition(KU_PER_TICK);
            return part.build();
        }).toList();
    }

    public static Map<BlockPos, Block> preview() {
        Map<BlockPos, Block> cells = new LinkedHashMap<>();
        for (var cell : layout().cells()) {
            String part = ((CellMatch.Part) cell.match()).name();
            cells.put(new BlockPos(cell.right(), cell.up(), cell.back()),
                    BuiltInRegistries.BLOCK.get(ResourceLocation.tryBuild("ssite", part)));
        }
        return Collections.unmodifiableMap(cells);
    }
}
