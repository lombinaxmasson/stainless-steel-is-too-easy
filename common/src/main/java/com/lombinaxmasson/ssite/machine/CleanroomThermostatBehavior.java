package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class CleanroomThermostatBehavior implements MachineBehavior {
    @Override public void tick(MachineBehaviorContext context) { CleanroomThermostatCore.tick(context); }

    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return false;
    }

    @Override public boolean canFill(MachineBehaviorContext context, int tank, Fluid fluid) {
        return tank == CleanroomThermostatCore.TANK && MachineFluids.matches(fluid, CleanroomThermostatCore.COOLANT_FIELD);
    }

    @Override public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return CleanroomThermostatCore.onUse(context, player, hand);
    }
}
