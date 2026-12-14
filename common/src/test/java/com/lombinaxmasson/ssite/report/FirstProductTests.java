package com.lombinaxmasson.ssite.report;

import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.ItemRef;
import com.lombinaxmasson.ssite.machine.ProcessMachines;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import gregtech.api.addon.recipe.RecipeMachine;
import gregtech.api.addon.recipe.RecipeTable;
import gregtech.api.energy.EnergyType;
import gregtech.content.data.MachineRecipeMapDefinitions;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Checks repeatable supply of each form. Quantities and actual recipe selection need machine tests. */
final class FirstProductTests {
    private FirstProductTests() {}

    // Only the host inputs and AOD melt available before the three products. Recovered shell
    // materials, catalysts, tooling and kept ingredients must be available before starting a batch.
    private static final Set<String> SUPPLIES = Set.of(
            "dust_Bauxite", "dust_Alunite", "dust_Borax", "dust_Calcium", "dust_Carbon", "dust_Graphite",
            "dust_Charcoal", "dust_Chromite", "dust_CoalCoke", "dust_Cobalt", "dust_Cooperite",
            "dust_Copper", "dust_Galena", "dust_Glass", "dust_Iron", "dust_Magnesium", "dust_Manganese",
            "dust_Molybdenite", "dust_Nickel", "dust_Phosphorus", "dust_PotassiumHydroxide", "dust_QuartzSand",
            "dust_Quicklime", "dust_Silicon", "dust_Silver", "dust_SodiumCarbonate", "dust_SodiumHydroxide",
            "dust_SodiumNitrate", "dust_VanadiumMagnetite", "dust_Wood", "dust_Zeolite", "dust_Zinc", "dust_Zircon",
            "dustTiny_SodiumCarbonate", "dustTiny_SodiumHydroxide", "dustTiny_Tin", "lens_Sapphire",
            "minecraft:glass_pane", "plate_Brass", "rotor_StainlessSteel", "wireFine_Gold",
            "Air", "DistW", "Hydrogen", "Nitrogen", "Oxygen", "Petrol", "Saltwater", "Steam", "Water",
            "Oil_Creosote", "Vinegar_Apple", "GenGas_Argon", "GenGas_Chlorine", "GenGas_HydrochloricAcid",
            "GenGas_Ammonia", "GenGas_HydrogenFluoride", "GenLiquid_NitricAcid", "GenLiquid_SulfuricAcid",
            "GenMolten_SolderingAlloy", "GenMolten_StainlessSteel");

    static void verify(List<RecipeDeclaration> rows) {
        var machines = new SsiteMachines();
        Map<String, Capacity> equipment = equipment();
        var registry = machines.addonMachines();
        var tables = machines.recipeTables();
        Set<String> ids = new HashSet<>();
        for (var process : ProcessMachines.values()) {
            var table = tables.stream().filter(t -> t.name().equals(process.map())).findFirst().orElseThrow();
            long power = 0;
            long starterPower = 0;
            for (var grade : process.grades()) {
                var machine = registry.stream().filter(RecipeMachine.class::isInstance)
                        .map(RecipeMachine.class::cast)
                        .filter(m -> m.casing().id().equals(process.machineId(grade))).findFirst().orElseThrow();
                int parallel = switch (grade) {
                    case BRONZE, STEEL -> 1;
                    case INVAR, ROTARY_STEEL, STAINLESS_STEEL -> 2;
                    case TITANIUM -> 4;
                };
                check(ids.add(machine.casing().id()) && machine.recipeMap().equals(table.name())
                                && machine.energy().perTick() > power && machine.parallel() == parallel
                                && machine.energy().rangeMin() == 1 && machine.energy().rangeMax() == machine.energy().perTick()
                                && table.needsOutputs() && !machine.constantEnergy(),
                        "machine tier and routing " + machine.casing().id());
                power = machine.energy().perTick();
                if (grade != ProcessMachines.Grade.TITANIUM) starterPower = power;
            }
            var capacity = new Capacity(table, power);
            // Titanium may depend on this production chain. Only count earlier grades for first products.
            equipment.put(table.name(), new Capacity(table, starterPower));
            var batches = rows.stream().filter(r -> r.map().equals(table.name())).toList();
            check(!batches.isEmpty(), "empty machine " + table.name());
            for (var row : batches) check(capacity.fits(row), "incompatible batch " + row.label());
        }
        check(ProcessMachines.values().length == 18 && ids.size() == 43, "process family and variant coverage");
        Map.of(ProcessMachines.REDUCTION_FURNACE, 28, ProcessMachines.PROCESS_FURNACE, 50,
                ProcessMachines.MELTING_FURNACE, 14, ProcessMachines.MIXER_SETTLER, 37,
                ProcessMachines.PRESSURE_REACTOR, 63, ProcessMachines.TUBULAR_REACTOR, 21,
                ProcessMachines.DIFFUSION_FURNACE, 7).forEach((family, count) ->
                check(rows.stream().filter(row -> row.map().equals(family.map())).count() == count,
                        "shared table coverage " + family));
        check(ProcessMachines.PRESSURE_REACTOR.grades().equals(List.of(
                        ProcessMachines.Grade.ROTARY_STEEL, ProcessMachines.Grade.TITANIUM)),
                "low-power polymerization still requires a steel reactor");
        var atmosphere = ProcessMachines.PROCESS_FURNACE;
        check(atmosphere.table().outputFluids() >= 3
                        && atmosphere.machine(ProcessMachines.Grade.STAINLESS_STEEL).energy().type().equals(EnergyType.HU),
                "atmosphere furnace exhaust and heat");
        for (var row : rows) {
            check(!row.map().equals("gt.recipe.calciner"), "unbound calciner recipe " + row.label());
            if (row.label().startsWith("m9-09/") || row.label().startsWith("m9-04/")
                    || row.label().startsWith("m9-05/") || row.label().startsWith("m9-06/")
                    || row.label().startsWith("m9-10/") || row.label().startsWith("wind-turbine/")) {
                check(equipment.containsKey(row.map()) && equipment.get(row.map()).fits(row),
                        "no suitable machine for " + row.label());
            }
        }
        var usable = rows.stream().filter(row -> equipment.containsKey(row.map())
                && equipment.get(row.map()).fits(row) && row.distinctFluids().isEmpty()).toList();
        var stock = new HashSet<>(SUPPLIES);
        int before;
        do {
            before = stock.size();
            for (var row : usable) {
                // The galvanized electrolyzer needs platinum wire. An aluminium upgrade cannot
                // supply the first aluminium for its own casing.
                if (row.map().equals("gt.recipe.electrolyzer") && (!stock.contains("dust_Platinum")
                        || row.perTick() > 64 && !stock.contains("dust_Aluminium"))) continue;
                if (!row.itemInputs().stream().allMatch(i -> i.kind() == RecipeDeclaration.ItemKind.SELECTOR
                        || stock.contains(key(i)))) continue;
                if (!row.fluidInputs().stream().allMatch(f -> stock.contains(f.field()))) continue;
                for (int i = 0; i < row.itemOutputs().size(); i++) {
                    if (i < row.outputChances().size() && row.outputChances().get(i) < 10000) continue;
                    stock.add(key(row.itemOutputs().get(i)));
                }
                row.fluidOutputs().forEach(f -> stock.add(f.field()));
            }
            // GT6CE 1.0.7 hand conversion, aluminate bath, cryolite mixer and graphite electrolysis.
            if (stock.contains("dust_Dicyandiamide")) stock.add("dustTiny_Dicyandiamide");
            if (stock.contains("dust_SodiumAluminate")) stock.add("dust_AluminiumHydroxide");
            if (stock.contains("dust_Alumina")) stock.add("GenLiquid_Cryolite");
            if (stock.containsAll(Set.of("dust_Platinum", "dust_Graphite", "dust_Alumina",
                    "GenLiquid_Cryolite", "GenLiquid_AluminiumFluoride"))) stock.add("dust_Aluminium");
        } while (stock.size() != before);
        for (String target : List.of("plate_PrecisionCasting", "chip_ChipElite", "ssite:fiberglass_wind_rotor")) {
            check(stock.contains(target), "no first batch from stainless steel for " + target);
        }
    }

    private static String key(ItemRef item) {
        return item.itemId().isEmpty() ? item.prefix() + "_" + item.material() : item.itemId();
    }

    // Only maps with a tested machine and supply. GT6CE 1.0.7 MachineRecipeMapDefinitions
    // supplies the actual slot and minimum input counts independently on each loader.
    private static Map<String, Capacity> equipment() {
        Map<String, Capacity> maps = new HashMap<>();
        for (var spec : MachineRecipeMapDefinitions.all()) {
            int supply = switch (spec.mNameInternal) {
                case "gt.recipe.autoclave", "gt.recipe.bath" -> 1;
                case "gt.recipe.catalyticcracking", "gt.recipe.steamcracking", "gt.recipe.crystallisationcrucible",
                        "gt.recipe.cutter", "gt.recipe.distillery", "gt.recipe.drying", "gt.recipe.freezer",
                        "gt.recipe.welder" -> 64;
                case "gt.recipe.electrolyzer", "gt.recipe.injector", "gt.recipe.loom", "gt.recipe.mixer",
                        "gt.recipe.press", "gt.recipe.roaster", "gt.recipe.rollingmill", "gt.recipe.wiremill" -> 128;
                case "gt.recipe.laserengraver" -> 256;
                case "gt.recipe.distillationtower" -> 512;
                default -> 0;
            };
            if (supply > 0) {
                maps.put(spec.mNameInternal, new Capacity(spec.mInputItemsCount, spec.mOutputItemsCount,
                        spec.mInputFluidCount, spec.mOutputFluidCount, spec.mMinimalInputItems,
                        spec.mMinimalInputFluids, spec.mMinimalInputs, supply));
            }
        }
        return maps;
    }

    private record Capacity(int itemsIn, int itemsOut, int fluidsIn, int fluidsOut,
                            int minItems, int minFluids, int minInputs, long power) {
        Capacity(RecipeTable table, long power) {
            this(table.inputItems(), table.outputItems(), table.inputFluids(), table.outputFluids(),
                    table.minimalInputItems(), table.minimalInputFluids(), table.minimalInputs(), power);
        }

        boolean fits(RecipeDeclaration row) {
            int items = row.itemInputs().size(), fluids = row.fluidInputs().size();
            return !row.displayOnly() && row.perTick() > 0 && row.perTick() <= power
                    && items >= minItems && fluids >= minFluids && items + fluids >= minInputs
                    && items <= itemsIn && fluids <= fluidsIn
                    && row.itemOutputs().size() <= itemsOut && row.fluidOutputs().size() <= fluidsOut;
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
