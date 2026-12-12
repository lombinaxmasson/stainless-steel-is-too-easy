package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineFace;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class CoalGasifierBehavior implements MachineBehavior {
    @Override public void tick(MachineBehaviorContext context) { CoalGasifierCore.tick(context); }

    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return slot == CoalGasifierCore.INPUT_SLOT && CoalGasifierCore.batchFor(stack) != CoalGasifierCore.BATCH_NONE;
    }

    @Override public boolean canFill(MachineBehaviorContext context, int tank, Fluid fluid) {
        return tank == CoalGasifierCore.MEDIUM_TANK && MachineFluids.matches(fluid, "Steam");
    }

    @Override public boolean acceptsEnergy(MachineBehaviorContext context, EnergyType type, MachineFace face,
                                           long size, long amount) {
        return EnergyType.EU.equals(type) && size > 0 && amount > 0;
    }
}
