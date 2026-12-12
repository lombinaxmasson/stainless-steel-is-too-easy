package com.lombinaxmasson.ssite.chemistry;

import java.util.List;

import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.FluidRef;
import gregtech.api.addon.platform.AddonFluids;
import gregtech.api.addon.platform.AddonRecipes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** NeoForge half of the fluid stacks used by {@link ChemistryRecipes}. */
public final class FluidBridge {
    private FluidBridge() {}

    /** Null when an item or fluid is missing; {@link ChemistryRecipes} records the name and skips the row. */
    public static AddonRecipes.Line line(ItemStack[] itemInputs, ItemStack[] itemOutputs,
                                         List<FluidRef> inputs, List<FluidRef> outputs,
                                         long duration, long perTick,
                                         int[] outputChances, int[] keptInputs) {
        FluidStack[] fluidInputs = fluids(inputs);
        FluidStack[] fluidOutputs = fluids(outputs);
        if (missingItems(itemInputs) || missingItems(itemOutputs)
                || (!inputs.isEmpty() && fluidInputs == null)
                || (!outputs.isEmpty() && fluidOutputs == null)) {
            return null;
        }
        return new AddonRecipes.Line(itemInputs, itemOutputs,
                fluidInputs, fluidOutputs, duration, perTick, 0,
                outputChances, keptInputs);
    }

    /** True when both fields resolve to distinct, registered fluids; missing or equal fluids yield false. */
    public static boolean distinct(String fieldA, String fieldB) {
        FluidStack a = AddonFluids.still(fieldA, 1);
        FluidStack b = AddonFluids.still(fieldB, 1);
        return a != null && !a.isEmpty() && b != null && !b.isEmpty() && a.getFluid() != b.getFluid();
    }

    private static boolean missingItems(ItemStack[] stacks) {
        if (stacks == null) return false;
        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) return true;
        }
        return false;
    }

    private static FluidStack[] fluids(List<FluidRef> fluids) {
        if (fluids.isEmpty()) return null;
        var stacks = new FluidStack[fluids.size()];
        boolean missing = false;
        for (int i = 0; i < fluids.size(); i++) {
            FluidRef fluid = fluids.get(i);
            FluidStack stack = AddonFluids.still(fluid.field(), fluid.amount());
            if (stack == null || stack.isEmpty()) {
                ChemistryRecipes.missing("fluid " + fluid.field());
                missing = true;
            }
            stacks[i] = stack;
        }
        return missing ? null : stacks;
    }
}
