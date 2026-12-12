package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineFace;
import net.minecraft.world.item.ItemStack;

public final class IrradiationReactorBehavior implements MachineBehavior {
    @Override public void tick(MachineBehaviorContext context) { IrradiationReactorCore.tick(context); }

    @Override public boolean onUse(MachineBehaviorContext context, net.minecraft.world.entity.player.Player player,
                                   net.minecraft.world.InteractionHand hand) {
        return IrradiationReactorCore.onUse(context, player, hand);
    }

    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return IrradiationReactorCore.canInsert(slot, stack);
    }

    @Override public boolean acceptsEnergy(MachineBehaviorContext context, EnergyType type, MachineFace face,
                                           long size, long amount) {
        return EnergyType.KU.equals(type) && size > 0 && amount > 0;
    }
}
