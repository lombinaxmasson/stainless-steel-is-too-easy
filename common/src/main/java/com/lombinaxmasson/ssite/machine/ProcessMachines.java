package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.recipe.RecipeMachine;
import gregtech.api.addon.recipe.RecipeTable;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;

import java.util.List;
import java.util.Locale;

import static com.lombinaxmasson.ssite.machine.ProcessMachines.Grade.*;

/** Each process owns one recipe table. Casing upgrades change throughput, never the input vocabulary. */
public enum ProcessMachines {
    // Item and fluid pairs are inputs/outputs. The last three counts are minimum items, fluids and total.
    REDUCTION_FURNACE("Reduction Furnace", EnergyType.HU,
            3, 3, 2, 1, 1, 0, 1, STEEL, INVAR, TITANIUM),
    CALCINING_FURNACE("Calcining Furnace", EnergyType.HU,
            3, 2, 2, 2, 0, 0, 1, STEEL, INVAR, TITANIUM),
    PROCESS_FURNACE("Atmosphere Furnace", EnergyType.HU,
            3, 3, 2, 3, 0, 1, 2, STAINLESS_STEEL, TITANIUM),
    MELTING_FURNACE("Melting Furnace", EnergyType.HU,
            3, 3, 1, 1, 1, 0, 2, STEEL, INVAR, TITANIUM),
    HEAT_TREATMENT_FURNACE("Heat Treatment Furnace", EnergyType.HU,
            2, 2, 1, 1, 1, 1, 2, INVAR, TITANIUM),
    MIXER_SETTLER("Mixer-Settler", EnergyType.RU,
            1, 1, 3, 2, 0, 1, 2, ROTARY_STEEL, TITANIUM),
    ION_EXCHANGE_COLUMN("Ion Exchange Column", EnergyType.RU,
            2, 2, 2, 2, 1, 1, 2, ROTARY_STEEL, TITANIUM),
    MEMBRANE_FILTER("Membrane Filter", EnergyType.EU,
            2, 1, 1, 1, 2, 1, 3, STEEL, STAINLESS_STEEL, TITANIUM),
    UV_OXIDIZER("UV Oxidizer", EnergyType.EU,
            1, 0, 2, 2, 1, 2, 3, STAINLESS_STEEL, TITANIUM),
    HYDROMETALLURGICAL_TANK("Hydrometallurgical Tank", EnergyType.RU,
            2, 3, 3, 3, 0, 1, 2, BRONZE, ROTARY_STEEL, TITANIUM),
    STIRRED_REACTOR("Stirred Reactor", EnergyType.RU,
            3, 2, 4, 3, 0, 0, 2, BRONZE, ROTARY_STEEL, TITANIUM),
    PRESSURE_REACTOR("Pressure Reactor", EnergyType.RU,
            3, 1, 4, 2, 0, 0, 2, ROTARY_STEEL, TITANIUM),
    INTERNAL_MIXER("Internal Mixer", EnergyType.RU,
            4, 1, 2, 0, 1, 0, 3, ROTARY_STEEL, TITANIUM),
    TUBULAR_REACTOR("Tubular Reactor", EnergyType.HU,
            2, 1, 3, 2, 0, 1, 2, STEEL, INVAR, TITANIUM),
    WET_SPINNING_MACHINE("Wet Spinning Machine", EnergyType.RU,
            1, 1, 1, 1, 1, 1, 2, ROTARY_STEEL, TITANIUM),
    POLISHER("Polishing Machine", EnergyType.RU,
            2, 1, 1, 1, 2, 1, 3, ROTARY_STEEL, TITANIUM),
    DIFFUSION_FURNACE("Semiconductor Furnace", EnergyType.HU,
            2, 1, 2, 1, 0, 1, 2, STAINLESS_STEEL, TITANIUM),
    VACUUM_COATER("Vacuum Coater", EnergyType.EU,
            3, 1, 1, 0, 2, 0, 2, STAINLESS_STEEL, TITANIUM);

    public enum Grade {
        BRONZE("Bronze", 1, 64, 1),
        STEEL("Steel", 1, 64, 1),
        ROTARY_STEEL("Steel", 2, 128, 2),
        INVAR("Invar", 2, 128, 2),
        STAINLESS_STEEL("StainlessSteel", 2, 128, 2),
        TITANIUM("Titanium", 3, 512, 4);

        final String material;
        final int tier;
        final int rating;
        final int parallel;

        Grade(String material, int tier, int rating, int parallel) {
            this.material = material;
            this.tier = tier;
            this.rating = rating;
            this.parallel = parallel;
        }
    }

    private final String id;
    private final String title;
    private final EnergyType energy;
    private final int itemsIn, itemsOut, fluidsIn, fluidsOut, minItems, minFluids, minTotal;
    private final List<Grade> grades;

    ProcessMachines(String title, EnergyType energy, int itemsIn, int itemsOut, int fluidsIn, int fluidsOut,
                    int minItems, int minFluids, int minTotal, Grade... grades) {
        this.id = name().toLowerCase(Locale.ROOT);
        this.title = title;
        this.energy = energy;
        this.itemsIn = itemsIn;
        this.itemsOut = itemsOut;
        this.fluidsIn = fluidsIn;
        this.fluidsOut = fluidsOut;
        this.minItems = minItems;
        this.minFluids = minFluids;
        this.minTotal = minTotal;
        this.grades = List.of(grades);
    }

    public String map() { return "ssite.recipe." + id; }

    public List<Grade> grades() { return grades; }

    public String machineId(Grade grade) {
        // Preserve both pre-existing block ids and their recipe table keys.
        if (this == REDUCTION_FURNACE && grade == STEEL || this == PROCESS_FURNACE && grade == STAINLESS_STEEL)
            return id;
        return id + "_" + (grade == ROTARY_STEEL ? STEEL : grade).name().toLowerCase(Locale.ROOT);
    }

    public RecipeTable table() {
        return RecipeTable.machine(map()).title(title).gui("ssite:textures/gui/recipes/aod.png")
                .inputItems(itemsIn).outputItems(itemsOut).inputFluids(fluidsIn).outputFluids(fluidsOut)
                .minimalInputItems(minItems).minimalInputFluids(minFluids).minimalInputs(minTotal)
                .needsOutputs(true).build();
    }

    public RecipeMachine machine(Grade grade) {
        if (!grades.contains(grade)) throw new IllegalArgumentException("Unsupported grade for " + id);
        String path = machineId(grade);
        MachineCasing casing = MachineCasing.builder(path, grade.material).machineType(path).tier(grade.tier).build();
        return RecipeMachine.builder(casing)
                .energy(EnergyInput.builder(energy, grade.rating).range(1, grade.rating).faces(MachineFace.BOTTOM).build())
                .recipeMap(map()).parallel(grade.parallel).efficiency(10000)
                .cheapOverclocking(false).constantEnergy(false)
                .io(MachineIo.builder()
                        .itemInputs(MachineFace.TOP)
                        .itemOutputs(MachineFace.BACK).itemAutoOutput(MachineFace.BACK)
                        .fluidInputs(MachineFace.LEFT)
                        .fluidOutputs(MachineFace.RIGHT).fluidAutoOutput(MachineFace.RIGHT)
                        .build())
                .build();
    }
}
