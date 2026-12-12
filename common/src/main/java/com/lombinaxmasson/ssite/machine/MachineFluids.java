package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.platform.AddonFluids;
import gregtech.api.addon.platform.FluidAccess;
import net.minecraft.world.level.material.Fluid;

/** Resolve GT fluid names at use time, after the host has populated its fluid table. */
final class MachineFluids {
    private MachineFluids() {}

    static boolean matches(Fluid fluid, String field) {
        var expected = AddonFluids.still(field, 1);
        return expected != null && !expected.isEmpty() && fluid == expected.getFluid();
    }

    static int amount(FluidAccess tanks, int tank, String field) {
        var stack = tanks.snapshot(tank);
        return stack != null && !stack.isEmpty() && matches(stack.getFluid(), field) ? stack.getAmount() : 0;
    }
}
