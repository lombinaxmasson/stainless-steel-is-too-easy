package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.SsiteAddon;
import gregtech.api.addon.machine.AddonMachine;
import gregtech.api.addon.machine.AddonMachineContributor;
import gregtech.api.addon.recipe.RecipeTable;

import java.util.List;

/** Compatibility entry point for the reduction family and the original steel machine. */
public final class ReductionFurnaceMachines implements AddonMachineContributor {
    public static final String MAP = "ssite.recipe.reduction_furnace";
    public static final String MACHINE_TYPE = "reduction_furnace";
    public static final int INPUT_ITEM_SLOTS = 3;
    public static final int OUTPUT_ITEM_SLOTS = 3;
    public static final int INPUT_FLUID_TANKS = 2;
    public static final int OUTPUT_FLUID_TANKS = 1;
    public static final long HU_PER_TICK = 64;

    @Override
    public String addonId() {
        return SsiteAddon.MOD_ID;
    }

    @Override
    public List<AddonMachine> addonMachines() {
        var family = ProcessMachines.REDUCTION_FURNACE;
        return family.grades().stream().<AddonMachine>map(family::machine).toList();
    }

    public static RecipeTable recipeTable() {
        return ProcessMachines.REDUCTION_FURNACE.table();
    }
}
