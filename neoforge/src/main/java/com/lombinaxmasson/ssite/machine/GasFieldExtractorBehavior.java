package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.energy.EnergyType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** NeoForge half of the KU drilling rig; the field budget and plan are loader-neutral. */
public final class GasFieldExtractorBehavior implements MachineBehavior {
    @Override
    public void tick(MachineBehaviorContext context) {
        GasFieldExtractorCore.tick(context);
    }

    @Override
    public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return false;
    }

    @Override
    public boolean canFill(MachineBehaviorContext context, int tank, FluidStack stack) {
        return false;
    }

    @Override
    public boolean acceptsEnergy(MachineBehaviorContext context, EnergyType type,
                                 gregtech.api.machine.MachineFace face, long size, long amount) {
        return EnergyType.KU.equals(type) && size > 0 && amount > 0;
    }
}
