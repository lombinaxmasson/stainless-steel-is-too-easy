package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class IonImplanterBehavior implements MachineBehavior {
    @Override
    public void tick(MachineBehaviorContext context) {
        IonImplanterCore.tick(context);
    }

    @Override
    public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return IonImplanterCore.canInsert(slot, stack);
    }

    @Override
    public boolean canFill(MachineBehaviorContext context, int tank, Fluid fluid) {
        return tank == IonImplanterCore.ARGON_TANK && MachineFluids.matches(fluid, "GenGas_Argon");
    }

    @Override
    public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return IonImplanterCore.onUse(context, player, hand);
    }
}
