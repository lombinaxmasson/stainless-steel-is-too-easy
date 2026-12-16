package com.lombinaxmasson.ssite.chemistry;

import com.lombinaxmasson.ssite.machine.ExoticProcessCatalog;
import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.lombinaxmasson.ssite.material.ExoticMetallurgyMaterials;

import java.util.HashSet;
import java.util.HashMap;
import com.lombinaxmasson.ssite.machine.ProcessMachines;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Checks startup reachability, required processing gates and metal conservation without registries. */
public final class ExoticMetallurgyTests {
    private static final Set<String> CUSTOM = ExoticMetallurgyMaterials.MATERIALS.stream()
            .map(m -> m.name()).collect(Collectors.toSet());
    private static final Set<String> FINAL = Set.of("i:dust:Naquadah", "i:dust:DuraniumElemental", "i:ingot:Trinium");

    private ExoticMetallurgyTests() {}

    public static void main(String[] args) {
        List<RecipeDeclaration> rows = ChemistryRecipes.declarations().stream()
                .filter(r -> r.label().startsWith("exotic/")).toList();
        check(!rows.isEmpty(), "the exotic module is registered");
        check(rows.stream().map(RecipeDeclaration::label).distinct().count() == rows.size(), "unique recipe labels");
        Set<String> reachable = reachable(rows, r -> true);
        check(reachable.containsAll(FINAL), "all three metals have independent startup paths");
        for (String material : CUSTOM) {
            check(reachable.contains("m:" + material), "reachable intermediate: " + material);
            check(rows.stream().anyMatch(r -> inputs(r).contains("m:" + material)),
                    "each intermediate has a consuming or recycling route: " + material);
        }
        required(rows, r -> !r.label().startsWith("exotic/pressure-leach"),
                "i:dust:Naquadah", "pressure digestion");
        required(rows, r -> !r.label().equals("exotic/todga-synthesis"), "i:dust:Naquadah", "TODGA manufacture");
        required(rows, r -> !r.label().equals("exotic/naquadah-defluorination"), "i:dust:Naquadah", "defluorination");
        required(rows, r -> !r.label().startsWith("exotic/salt-startup-purification"),
                "i:dust:DuraniumElemental", "first carrier-salt charge");
        required(rows, r -> !r.label().equals("exotic/duranium-dry-fluoride"),
                "i:dust:DuraniumElemental", "dry fluoride feed");
        required(rows, r -> !r.label().startsWith("exotic/trinium-deposition"),
                "i:ingot:Trinium", "low-pressure deposition");
        required(rows, r -> !r.label().equals("exotic/trinium-degassing"), "i:ingot:Trinium", "deposit degassing");
        check(rows.stream().filter(r -> r.map().equals("gt.recipe.bath")).allMatch(r -> r.perTick() == 1),
                "automatic-time baths use one TIME per tick");
        check(rows.stream().filter(r -> ExoticProcessCatalog.MACHINES.stream().anyMatch(m -> r.map().equals(ExoticProcessCatalog.map(m)))).allMatch(RecipeDeclaration::displayOnly),
                "controlled steps cannot execute as unconditional map recipes");
        for (ReactorTier tier : ReactorTier.values()) {
            var displayed = rows.stream().filter(r -> r.map().equals(ExoticProcessCatalog.map(tier.type()))).toList();
            int expected = 0;
            for (var base : ExoticProcessCatalog.RECIPES) {
                for (int portions : new int[]{4, 8, 16}) {
                    if (!ExoticProcessCatalog.canStart(tier.type(), base, portions)) continue;
                    expected++;
                    var charge = ExoticProcessCatalog.scaled(base, portions);
                    check(displayed.stream().anyMatch(r -> r.displayOnly() && r.label().startsWith(base.id())
                                    && r.perTick() == charge.euPerTick()
                                    && r.duration() == (ExoticProcessCatalog.DIGESTER.equals(base.machine()) ? 800 : base.ticks())),
                            "missing display " + tier + " " + base.id() + " x " + portions);
                }
            }
            check(displayed.size() == expected, "only eligible charges appear on " + tier);
        }
        metalConservation(rows);
        recycleLosses(rows);
        machineCapacity(rows);
        System.out.println("ExoticMetallurgyTests: startup, seven gates, intermediates and conservation passed.");
    }

    private static void required(List<RecipeDeclaration> rows, Predicate<RecipeDeclaration> enabled,
                                 String result, String gate) {
        check(!reachable(rows, enabled).contains(result), "metal cannot bypass " + gate);
    }

    private static Set<String> reachable(List<RecipeDeclaration> rows, Predicate<RecipeDeclaration> enabled) {
        Set<String> result = rows.stream().flatMap(r -> inputs(r).stream())
                .filter(s -> !s.startsWith("m:") && !FINAL.contains(s)).collect(Collectors.toCollection(HashSet::new));
        boolean changed;
        do {
            changed = false;
            for (RecipeDeclaration row : rows) {
                if (enabled.test(row) && result.containsAll(inputs(row))) changed |= result.addAll(outputs(row));
            }
        } while (changed);
        return result;
    }

    private static Set<String> inputs(RecipeDeclaration row) {
        Set<String> result = new HashSet<>();
        row.itemInputs().forEach(i -> result.add(itemKey(i)));
        row.fluidInputs().forEach(f -> result.add(fluidKey(f.field())));
        return result;
    }

    private static Set<String> outputs(RecipeDeclaration row) {
        Set<String> result = new HashSet<>();
        row.itemOutputs().forEach(i -> result.add(itemKey(i)));
        row.fluidOutputs().forEach(f -> result.add(fluidKey(f.field())));
        return result;
    }

    private static String itemKey(RecipeDeclaration.ItemRef item) {
        return CUSTOM.contains(item.material()) ? "m:" + item.material()
                : "i:" + item.prefix() + ":" + item.material();
    }

    private static String fluidKey(String fluid) {
        String material = fluid.replaceFirst("^Gen(?:Liquid|Gas)_", "");
        return CUSTOM.contains(material) ? "m:" + material : "f:" + fluid;
    }

    private static void metalConservation(List<RecipeDeclaration> rows) {
        Map<String, Double> naquadah = weights("Naquadah NaquadahEnriched Naquadria NaquadahConcentrate "
                + "NaquadahLeachLiquor ClarifiedNaquadahLiquor DefluorinatedNaquadahCake NaquadahNitrateLiquor "
                + "NaquadahLoadedTodga WashedNaquadahTodga PureNaquadahSolution NaquadahOxide CrudeNaquadah");
        Map<String, Double> duranium = weights("DuraniumElemental WetDuraniumFeed DryDuraniumFeed "
                + "DuraniumSaltCake DuraniumSponge DuraniumHexafluoride DuraniumHexachloride "
                + "DuraniumHexabromide DuraniumHexaiodide DuraniumHexaastatide");
        duranium.put("DiduraniumTrioxide", 2.0 / 5.0);
        duranium.replaceAll((name, amount) -> name.startsWith("DuraniumHexa") ? 1.0 / 7.0 : amount);
        duranium.put("Duranium", 7.0 / 8.0);
        Map<String, Double> trinium = weights("Trinium TriniumConcentrate TriniumLeachLiquor TriniumHydroxide "
                + "CrudeTrinium CrudeTriniumIodide TriniumIodide TriniumDeposit DegassedTrinium");
        for (var metal : List.of(naquadah, duranium, trinium)) {
            for (RecipeDeclaration row : rows) {
                double in = quantity(row.itemInputs(), row.fluidInputs(), metal);
                double out = quantity(row.itemOutputs(), row.fluidOutputs(), metal);
                check(out <= in + 0.000001, "no target-metal multiplication: " + row.label());
            }
        }
    }

    private static Map<String, Double> weights(String names) {
        return java.util.Arrays.stream(names.split(" "))
                .collect(Collectors.toMap(s -> s, s -> 1.0));
    }

    private static double quantity(List<RecipeDeclaration.ItemRef> items, List<RecipeDeclaration.FluidRef> fluids,
                                   Map<String, Double> weights) {
        double result = 0;
        for (var item : items) {
            double size = item.prefix().endsWith("Tiny") ? 1.0 / 9 : 1.0;
            result += weights.getOrDefault(item.material(), 0.0) * item.count() * size;
        }
        for (var fluid : fluids) {
            String material = fluid.field().replaceFirst("^Gen(?:Liquid|Gas)_", "");
            result += weights.getOrDefault(material, 0.0) * fluid.amount() / 1000;
        }
        return result;
    }

    private static void recycleLosses(List<RecipeDeclaration> rows) {
        for (String label : List.of("exotic/leach-purge", "exotic/salt-regeneration", "exotic/todga-regeneration")) {
            RecipeDeclaration row = rows.stream().filter(r -> r.label().equals(label)).findFirst().orElseThrow();
            String carrier = label.equals("exotic/salt-regeneration") ? "GenLiquid_PurifiedFluorideSalt"
                    : label.equals("exotic/leach-purge") ? "GenLiquid_PurgedFluorosulfateLeach" : "GenLiquid_TodgaSolvent";
            int amount = row.fluidOutputs().stream().filter(f -> f.field().equals(carrier))
                    .mapToInt(RecipeDeclaration.FluidRef::amount).sum();
            check(amount > 0 && amount < 1000, "recycling requires carrier makeup: " + label);
        }
        RecipeDeclaration residue = rows.stream().filter(r -> r.label().equals("exotic/salt-residue-recovery"))
                .findFirst().orElseThrow();
        double recoveredSodiumFluoride = residue.itemOutputs().get(0).count() / 9.0;
        double sodiumFluorideLost = residue.itemInputs().get(0).count() * 0.05;
        check(recoveredSodiumFluoride <= sodiumFluorideLost, "salt recovery cannot create sodium fluoride");
    }

    private static void machineCapacity(List<RecipeDeclaration> rows) {
        // GT6CE 1.0.7 final RecipeDump limits, including the automatic-time bath contract.
        Map<String, int[]> limits = new HashMap<>(Map.of(
                "gt.recipe.bath", new int[]{6, 6, 1, 3, 1, 1, 2},
                "gt.recipe.mixer", new int[]{6, 1, 6, 2, 0, 0, 2},
                "gt.recipe.centrifuge", new int[]{1, 6, 1, 6, 0, 0, 0},
                "gt.recipe.electrolyzer", new int[]{2, 6, 2, 6, 0, 0, 1},
                "gt.recipe.distillationtower", new int[]{1, 3, 1, 9, 0, 0, 1},
                "gt.recipe.compressor", new int[]{1, 1, 0, 0, 1, 0, 0}));
        for (var process : ProcessMachines.values()) {
            var table = process.table();
            limits.put(table.name(), new int[]{table.inputItems(), table.outputItems(),
                    table.inputFluids(), table.outputFluids(), table.minimalInputItems(),
                    table.minimalInputFluids(), table.minimalInputs()});
        }
        for (RecipeDeclaration row : rows) {
            if (row.displayOnly()) continue;
            int[] cap = limits.get(row.map());
            check(cap != null, "audited host map: " + row.map());
            int si = row.itemInputs().size(), so = row.itemOutputs().size();
            int fi = row.fluidInputs().size(), fo = row.fluidOutputs().size();
            check(si <= cap[0] && so <= cap[1] && fi <= cap[2] && fo <= cap[3]
                            && si >= cap[4] && fi >= cap[5] && si + fi >= cap[6],
                    "host slot capacity and minimum inputs: " + row.label());
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
