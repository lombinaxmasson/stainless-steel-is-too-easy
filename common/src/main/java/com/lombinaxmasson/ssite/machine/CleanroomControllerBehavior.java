package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class CleanroomControllerBehavior implements MachineBehavior {
    private final CleanroomControllerCore core = new CleanroomControllerCore();

    @Override public void tick(MachineBehaviorContext context) { core.tick(context); }

    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return false;
    }

    @Override public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return CleanroomControllerCore.onUse(context, player, hand);
    }

    @Override public void beforeBreak(MachineBehaviorContext context) {
        if (!context.level().isClientSide) CleanroomEnvironment.withdraw(context.level(), context.pos());
    }
}
