package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/** NeoForge shell for the shared electron-beam ledger. */
public final class ElectronBeamBehavior implements MachineBehavior {
    @Override
    public void tick(MachineBehaviorContext context) {
        ElectronBeamCore.tick(context);
    }

    @Override
    public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return ElectronBeamCore.canInsert(slot, stack);
    }

    @Override
    public boolean canFill(MachineBehaviorContext context, int tank, FluidStack stack) {
        return false;
    }

    @Override
    public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return ElectronBeamCore.onUse(context, player, hand);
    }
}
