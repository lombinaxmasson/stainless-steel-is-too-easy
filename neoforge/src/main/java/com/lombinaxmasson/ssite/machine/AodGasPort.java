package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.platform.PartBehavior;
import gregtech.api.addon.platform.PartContext;
import net.neoforged.neoforge.fluids.FluidStack;

/** The GT part callback takes the loader's native fluid stack. */
record AodGasPort(String field) implements PartBehavior {
    @Override public boolean canFill(PartContext context, int tank, FluidStack stack) {
        return tank == 0 && stack != null && !stack.isEmpty() && MachineFluids.matches(stack.getFluid(), field);
    }

    @Override public boolean canDrain(PartContext context, int tank) { return false; }
}
