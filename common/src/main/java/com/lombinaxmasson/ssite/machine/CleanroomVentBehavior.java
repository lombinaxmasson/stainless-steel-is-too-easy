package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class CleanroomVentBehavior implements MachineBehavior {
    @Override public void tick(MachineBehaviorContext context) { CleanroomVentCore.tick(context); }

    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return CleanroomVentCore.canInsert(slot, stack);
    }

    @Override public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return CleanroomVentCore.onUse(context, player, hand);
    }
}
