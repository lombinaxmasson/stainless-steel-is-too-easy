package com.lombinaxmasson.ssite.machine;

import java.util.List;

/** One material ledger for both recipe-browser rows and the controlled batch machines. */
public final class ExoticProcessCatalog {
    public static final String DIGESTER = "pressure_digester";
    public static final String SALT = "molten_salt_reactor";
    public static final String DEPOSITION = "iodide_deposition_furnace";
    public static final String LARGE_REACTOR = "large_process_reactor";
    public static final List<String> MACHINES = List.of(DIGESTER, SALT, DEPOSITION);

    public record Solid(String prefix, String material, int count) {
        public Solid(String material, int count) { this("dust", material, count); }
        public Solid {
            if (prefix == null || prefix.isBlank() || material == null || material.isBlank()
                    || count <= 0 || count > 64) throw new IllegalArgumentException("Invalid solid charge");
        }
    }

    public record Fluid(String name, int amount) {
        public Fluid {
            if (name == null || name.isBlank() || amount <= 0 || amount > 16_000)
                throw new IllegalArgumentException("Invalid fluid charge");
        }
    }

    public record Recipe(String id, String machine, List<Solid> inputs, List<Solid> outputs,
                         List<Fluid> fluidInputs, List<Fluid> fluidOutputs, int ticks, long euPerTick) {
        public Recipe {
            inputs = List.copyOf(inputs);
            outputs = List.copyOf(outputs);
            fluidInputs = List.copyOf(fluidInputs);
            fluidOutputs = List.copyOf(fluidOutputs);
            if (!MACHINES.contains(machine) || inputs.size() > 2 || outputs.size() > 2
                    || fluidInputs.size() > 2 || fluidOutputs.size() > 2 || ticks <= 0 || euPerTick <= 0)
                throw new IllegalArgumentException("Invalid controlled process " + id);
        }
    }

    // Append only: the one-based positions are persisted in active batches.
    public static final List<Recipe> RECIPES = List.of(
            new Recipe("exotic/pressure-leach", DIGESTER,
                    List.of(new Solid("NaquadahConcentrate", 1)), List.of(),
                    List.of(new Fluid("GenLiquid_ActivatedFluorosulfateLeach", 1000)),
                    List.of(new Fluid("GenLiquid_NaquadahLeachLiquor", 1000),
                            new Fluid("GenLiquid_SpentFluorosulfateLeach", 1000)), 400, 256),
            new Recipe("exotic/duranium-salt-reduction", SALT,
                    List.of(new Solid("DryDuraniumFeed", 1), new Solid("Calcium", 3)),
                    List.of(new Solid("DuraniumSaltCake", 1)),
                    List.of(new Fluid("GenLiquid_PurifiedFluorideSalt", 1000)),
                    List.of(new Fluid("GenLiquid_ContaminatedFluorideSalt", 1000)), 400, 512),
            new Recipe("exotic/salt-startup-purification", SALT,
                    List.of(new Solid("DryFluorideSalt", 4)), List.of(), List.of(),
                    List.of(new Fluid("GenLiquid_PurifiedFluorideSalt", 1000)), 240, 256),
            new Recipe("exotic/salt-regeneration", SALT, List.of(),
                    List.of(new Solid("FluorideSaltResidue", 1)),
                    List.of(new Fluid("GenLiquid_ContaminatedFluorideSalt", 1000)),
                    List.of(new Fluid("GenLiquid_PurifiedFluorideSalt", 950)), 200, 256),
            new Recipe("exotic/trinium-deposition", DEPOSITION,
                    List.of(new Solid("stick", "Tungsten", 2)),
                    List.of(new Solid("TriniumDeposit", 1), new Solid("Tungsten", 1)),
                    List.of(new Fluid("GenGas_TriniumIodide", 1000)),
                    List.of(new Fluid("GenGas_Iodine", 1000)), 600, 512));

    public static String map(String machine) { return "ssite.recipe." + machine; }
    public static boolean supports(String machine, Recipe recipe) {
        return LARGE_REACTOR.equals(machine) || recipe.machine().equals(machine);
    }
    public static Recipe recipe(int batch) {
        return batch > 0 && batch <= RECIPES.size() ? RECIPES.get(batch - 1) : null;
    }
    private ExoticProcessCatalog() {}
}
