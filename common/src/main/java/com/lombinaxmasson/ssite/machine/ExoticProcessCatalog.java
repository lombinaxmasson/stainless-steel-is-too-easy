package com.lombinaxmasson.ssite.machine;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** One material ledger for both recipe-browser rows and the controlled batch machines. */
public final class ExoticProcessCatalog {
    public static final String DIGESTER = "pressure_digester";
    public static final String SALT = "molten_salt_reactor";
    public static final String DEPOSITION = "iodide_deposition_furnace";
    public static final String LARGE_REACTOR = "large_process_reactor";
    public static final List<String> MACHINES = List.of(DIGESTER, SALT, DEPOSITION);
    public static final int LEACH = 1, TRIAL = 6;
    public static final int CONTROL_POINTS = 3_200;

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
                    List.of(new Fluid("GenGas_Iodine", 1000)), 600, 512),
            new Recipe("exotic/water-trial", DIGESTER, List.of(), List.of(),
                    List.of(new Fluid("Water", 1000)), List.of(), CONTROL_POINTS, 1_280));

    public static String map(String machine) { return "ssite.recipe." + machine; }

    /** Compatibility with the original one-portion reservations. New starts must use canStart. */
    public static boolean supports(String machine, Recipe recipe) {
        return LARGE_REACTOR.equals(machine) || recipe.machine().equals(machine);
    }

    public static Recipe recipe(int batch) {
        return batch > 0 && batch <= RECIPES.size() ? RECIPES.get(batch - 1) : null;
    }

    public static ReactorTier minimum(Recipe recipe) {
        return switch (recipe.id()) {
            case "exotic/salt-startup-purification", "exotic/salt-regeneration", "exotic/water-trial" -> ReactorTier.IV;
            case "exotic/pressure-leach" -> ReactorTier.LUV;
            case "exotic/trinium-deposition" -> ReactorTier.ZPM;
            case "exotic/duranium-salt-reduction" -> ReactorTier.UV;
            default -> throw new IllegalArgumentException("Unknown controlled process " + recipe.id());
        };
    }

    public static boolean canStart(String machine, Recipe recipe, int portions) {
        if (recipe == null) return false;
        ReactorTier tier = ReactorTier.of(machine);
        if (tier == null) {
            return portions == 1 && SALT.equals(machine) && SALT.equals(recipe.machine())
                    && minimum(recipe) == ReactorTier.IV;
        }
        if (portions != 4 && portions != 8 && portions != 16) return false;
        if (recipe.id().equals(recipe(TRIAL).id())) return portions == 4;
        int extraTiers = tier.tier() - minimum(recipe).tier();
        return extraTiers >= 0 && portions <= (4 << extraTiers);
    }

    // Precompute the immutable charges once. The tick loop and the browser use the same ledger.
    private static final Map<String, List<Recipe>> CHARGES = RECIPES.stream().collect(Collectors.toUnmodifiableMap(
            Recipe::id, base -> List.of(charge(base, 4), charge(base, 8), charge(base, 16))));

    public static Recipe scaled(Recipe base, int portions) {
        return switch (portions) {
            case 1 -> base;
            case 4 -> CHARGES.get(base.id()).get(0);
            case 8 -> CHARGES.get(base.id()).get(1);
            case 16 -> CHARGES.get(base.id()).get(2);
            default -> throw new IllegalArgumentException("Invalid process batch size " + portions);
        };
    }

    private static Recipe charge(Recipe base, int portions) {
        int ticks = DIGESTER.equals(base.machine()) ? CONTROL_POINTS : base.ticks();
        long euPerTick = minimum(base).voltage() * 5 / 8 * (portions / 4);
        return new Recipe(base.id(), base.machine(), solids(base.inputs(), portions), solids(base.outputs(), portions),
                fluids(base.fluidInputs(), portions), fluids(base.fluidOutputs(), portions), ticks, euPerTick);
    }

    private static List<Solid> solids(List<Solid> solids, int portions) {
        return solids.stream().map(s -> new Solid(s.prefix(), s.material(), s.count() * portions)).toList();
    }

    private static List<Fluid> fluids(List<Fluid> fluids, int portions) {
        return fluids.stream().map(f -> new Fluid(f.name(), f.amount() * portions)).toList();
    }

    public static long heat(Recipe base, int portions) {
        return portions == 1 ? 64 : minimum(base).heatLimit() * 3 / 4 * (portions / 4);
    }

    public static long kinetic(Recipe base, int portions) {
        if (!DIGESTER.equals(base.machine())) return 0;
        return portions == 1 ? 16 : minimum(base).kineticLimit() * 3 / 4 * (portions / 4);
    }

    private ExoticProcessCatalog() {}
}
