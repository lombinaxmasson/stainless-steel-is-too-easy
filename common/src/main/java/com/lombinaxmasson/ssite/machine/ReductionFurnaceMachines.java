package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.SsiteAddon;
import gregtech.api.addon.machine.AddonMachine;
import gregtech.api.addon.machine.AddonMachineContributor;
import gregtech.api.addon.recipe.RecipeMachine;
import gregtech.api.addon.recipe.RecipeTable;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;

import java.util.List;

/** A steel HU recipe machine for explicitly selected early metallurgy processes. */
public final class ReductionFurnaceMachines implements AddonMachineContributor {
    public static final String MAP = "ssite.recipe.reduction_furnace";
    public static final String MACHINE_TYPE = "reduction_furnace";
    public static final int INPUT_ITEM_SLOTS = 3;
    public static final int OUTPUT_ITEM_SLOTS = 3;
    public static final int INPUT_FLUID_TANKS = 1;
    public static final int OUTPUT_FLUID_TANKS = 1;
    public static final long HU_PER_TICK = 64;

    @Override
    public String addonId() {
        return SsiteAddon.MOD_ID;
    }

    @Override
    public List<AddonMachine> addonMachines() {
        return List.of(RecipeMachine.builder(MachineCasing.builder(MACHINE_TYPE, "Steel")
                        .machineType(MACHINE_TYPE).tier(1).build())
                // HU advances recipe work; the packet rating does not represent a temperature.
                .energy(EnergyInput.builder(EnergyType.HU, HU_PER_TICK)
                        .range(1, HU_PER_TICK).faces(MachineFace.BOTTOM).build())
                .recipeMap(MAP)
                .parallel(1).efficiency(10000).cheapOverclocking(false)
                // An interrupted heat supply preserves the batch without simulating cooling.
                .constantEnergy(false)
                .io(MachineIo.builder()
                        .itemInputs(MachineFace.TOP)
                        .itemOutputs(MachineFace.BACK).itemAutoOutput(MachineFace.BACK)
                        .fluidInputs(MachineFace.LEFT)
                        .fluidOutputs(MachineFace.RIGHT).fluidAutoOutput(MachineFace.RIGHT)
                        .build())
                .build());
    }

    public static RecipeTable recipeTable() {
        return RecipeTable.machine(MAP)
                .title("Reduction Furnace")
                .gui("ssite:textures/gui/recipes/aod.png")
                .inputItems(INPUT_ITEM_SLOTS).outputItems(OUTPUT_ITEM_SLOTS)
                .inputFluids(INPUT_FLUID_TANKS).outputFluids(OUTPUT_FLUID_TANKS)
                // A gas is required only by recipes that explicitly declare one.
                .minimalInputItems(1).minimalInputFluids(0).minimalInputs(1)
                .needsOutputs(true)
                .build();
    }
}
