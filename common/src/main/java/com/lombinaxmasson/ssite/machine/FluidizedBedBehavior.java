package com.lombinaxmasson.ssite.machine;

import gregtech.api.energy.EnergyType;
import gregtech.api.addon.platform.AddonTool;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.machine.MachineFace;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class FluidizedBedBehavior implements MachineBehavior {
    @Override public void tick(MachineBehaviorContext context) { FluidizedBedCore.tick(context, FluidizedBedCore::fuel); }
    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return slot == FluidizedBedCore.FUEL_SLOT && FluidizedBedCore.fuel(stack) != null;
    }
    @Override public boolean acceptsEnergy(MachineBehaviorContext context, EnergyType type, MachineFace face, long size, long amount) {
        return EnergyType.KU.equals(type) && size > 0 && amount > 0;
    }
    @Override public boolean onTool(MachineBehaviorContext context, AddonTool tool, Player player,
                                    InteractionHand hand, MachineFace face) {
        if (tool != AddonTool.SCREWDRIVER) return false;
        FluidizedBedCore.initialize(context.state());
        int power = FluidizedBedCore.power(context.state().getLong(FluidizedBedCore.K_POWER)) % 4 + 1;
        context.state().setLong(FluidizedBedCore.K_POWER, power);
        player.displayClientMessage(Component.translatable("ssite.fluidized_bed.power", power,
                FluidizedBedCore.outputRate(power), FluidizedBedCore.kuPerTick(power)), true);
        return true;
    }
}
