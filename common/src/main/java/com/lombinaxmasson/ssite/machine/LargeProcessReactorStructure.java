package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Offsets from the front controller at OBJ cell (1, 1, 0). */
public final class LargeProcessReactorStructure {
    public static final String MACHINE_TYPE = ExoticProcessCatalog.LARGE_REACTOR;
    public static final String CASING = MACHINE_TYPE + "_casing", ITEM_IN = MACHINE_TYPE + "_item_in",
            FLUID_IN = MACHINE_TYPE + "_fluid_in", ITEM_OUT = MACHINE_TYPE + "_item_out",
            FLUID_OUT = MACHINE_TYPE + "_fluid_out", EU_IN = MACHINE_TYPE + "_eu_in",
            KU_IN = MACHINE_TYPE + "_ku_in", HU_IN = MACHINE_TYPE + "_hu_in";
    public static final long HEAT_PER_TICK = 64, KU_PER_TICK = 16;
    private static final List<String> SHARED = List.of(CASING, ITEM_IN, FLUID_IN, ITEM_OUT, FLUID_OUT);
    private static final Map<String, ReactorTier> PART_TIERS = tieredParts();

    private LargeProcessReactorStructure() {}

    private static Map<String, ReactorTier> tieredParts() {
        var tiers = new LinkedHashMap<String, ReactorTier>();
        for (ReactorTier tier : ReactorTier.values()) {
            tiers.put(lining(tier), tier);
            tiers.put(euIn(tier), tier);
            tiers.put(kuIn(tier), tier);
            tiers.put(huIn(tier), tier);
        }
        return Map.copyOf(tiers);
    }

    public static String lining(ReactorTier tier) { return tier == ReactorTier.IV ? CASING : tier.type() + "_lining"; }
    public static String euIn(ReactorTier tier) { return tier.type() + "_eu_in"; }
    public static String kuIn(ReactorTier tier) { return tier.type() + "_ku_in"; }
    public static String huIn(ReactorTier tier) { return tier.type() + "_hu_in"; }
    public static boolean isEuIn(String name) { return name.endsWith("_eu_in") && PART_TIERS.containsKey(name); }
    public static boolean isKuIn(String name) { return name.endsWith("_ku_in") && PART_TIERS.containsKey(name); }
    public static boolean isHuIn(String name) { return name.endsWith("_hu_in") && PART_TIERS.containsKey(name); }
    public static boolean isPart(String name) { return SHARED.contains(name) || PART_TIERS.containsKey(name); }

    private static final class Layouts {
        static final Map<ReactorTier, StructureLayout> BY_TIER = Arrays.stream(ReactorTier.values())
                .collect(Collectors.toUnmodifiableMap(Function.identity(), LargeProcessReactorStructure::createLayout));
    }

    public static StructureLayout layout() { return layout(ReactorTier.IV); }
    public static StructureLayout layout(ReactorTier tier) { return Layouts.BY_TIER.get(tier); }

    private static StructureLayout createLayout(ReactorTier tier) {
        var layout = StructureLayout.builder(tier.type());
        var bottom = StructurePorts.builder().energyInput(PortRule.faces(MachineFace.BOTTOM)).build();
        for (int x = -1; x <= 1; x++) for (int z = 0; z <= 2; z++) {
            if (x == 0 && z == 1) layout.cell(x, -1, z, CellMatch.part(CASING), StructureRole.CASING);
            else add(layout, x, -1, z, huIn(tier), StructureRole.ENERGY_INPUT, bottom);
        }
        for (int y = 0; y <= 2; y++) {
            if (y != 0) layout.cell(0, y, 0, CellMatch.part(CASING), StructureRole.CASING);
            layout.cell(-1, y, 1, CellMatch.part(y == 0 ? kuIn(tier) : CASING), StructureRole.CASING);
            if (y != 2) layout.cell(0, y, 1, CellMatch.part(lining(tier)), StructureRole.CASING);
            if (y != 0) layout.cell(0, y, 2, CellMatch.part(CASING), StructureRole.CASING);
        }
        add(layout, 0, 0, 2, euIn(tier), StructureRole.ENERGY_INPUT,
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
        var parts = new ArrayList<LayoutPart>();
        for (String name : SHARED) parts.add(part(name, ReactorTier.IV).build());
        for (ReactorTier tier : ReactorTier.values()) {
            if (tier != ReactorTier.IV) parts.add(part(lining(tier), tier).build());
            parts.add(part(euIn(tier), tier).build());
            long limit = tier.kineticLimit();
            // GT6CE 1.0.10 requires a positive condition. ProcessReactorDriveMixin lets the recipe debit it.
            parts.add(part(kuIn(tier), tier).energyInput(EnergyInput.builder(EnergyType.KU, limit)
                    .range(1, limit).faces(MachineFace.FRONT).capacity(2 * limit).build())
                    .condition(KU_PER_TICK).build());
            parts.add(part(huIn(tier), tier).build());
        }
        return List.copyOf(parts);
    }

    private static LayoutPart.Builder part(String name, ReactorTier tier) {
        String material = switch (tier) {
            case IV -> "TungstenSteel";
            case LUV -> "Iridium";
            case ZPM -> "OsmiumElemental";
            case UV -> "Trinitanium";
        };
        String texture = name.substring(tier.type().length() + 1);
        return LayoutPart.builder(name, material).hardness(8)
                .texture("block/machine/large_process_reactor/" + ("lining".equals(texture) ? "casing" : texture));
    }

    public static Map<BlockPos, Block> preview() { return preview(ReactorTier.IV); }

    public static Map<BlockPos, Block> preview(ReactorTier tier) {
        Map<BlockPos, Block> cells = new LinkedHashMap<>();
        for (var cell : layout(tier).cells()) {
            String part = ((CellMatch.Part) cell.match()).name();
            cells.put(new BlockPos(cell.right(), cell.up(), cell.back()),
                    BuiltInRegistries.BLOCK.get(ResourceLocation.tryBuild("ssite", part)));
        }
        return Collections.unmodifiableMap(cells);
    }

    public record Diagnosis(int lowest, String missing) {}

    /** Diagnostic only. The layout matcher owns formation, claims and power routing. */
    public static Diagnosis diagnose(MachineBehaviorContext context, ReactorTier tier) {
        int lowest = tier.tier();
        String missing = "";
        for (var cell : layout(tier).cells()) {
            String expected = ((CellMatch.Part) cell.match()).name();
            BlockPos target = LargeAodStructure.world(context.pos(), context.facing(), cell.right(), cell.up(), cell.back());
            boolean loaded = context.level().hasChunkAt(target);
            if (loaded) {
                var id = BuiltInRegistries.BLOCK.getKey(context.level().getBlockState(target).getBlock());
                if (id.getNamespace().equals("ssite")) {
                    if (expected.equals(id.getPath())) continue;
                    // Only the two central cells use the shared casing as an IV lining.
                    boolean lining = cell.right() == 0 && cell.back() == 1 && (cell.up() == 0 || cell.up() == 1);
                    ReactorTier actual = PART_TIERS.get(id.getPath());
                    if (actual != null && (lining || !CASING.equals(id.getPath())))
                        lowest = Math.min(lowest, actual.tier());
                }
            }
            if (!missing.isEmpty()) continue;
            String port = isEuIn(expected) ? "EU " : isKuIn(expected) ? "KU " : isHuIn(expected) ? "HU " : "";
            missing = (loaded ? port : "? ") + "(" + cell.right() + "," + cell.up() + "," + cell.back() + ")";
        }
        return new Diagnosis(lowest, missing);
    }
}
