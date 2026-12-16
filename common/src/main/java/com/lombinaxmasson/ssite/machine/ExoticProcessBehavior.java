package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineFace;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class ExoticProcessBehavior implements MachineBehavior {
    private final String machine;
    private final ReactorTier tier;
    public ExoticProcessBehavior(String machine) {
        this.machine = machine;
        this.tier = ReactorTier.of(machine);
    }

    @Override public void tick(MachineBehaviorContext context) { ExoticProcessCore.tick(machine, context); }
    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return ExoticProcessCore.canInsert(machine, slot, stack);
    }
    @Override public boolean canFill(MachineBehaviorContext context, int tank, Fluid fluid) {
        if (tank == ExoticProcessCore.ARGON_TANK)
            return (tier != null || ExoticProcessCatalog.SALT.equals(machine) || ExoticProcessCore.legacy(context.state())
                    && ExoticProcessCatalog.DEPOSITION.equals(machine)) && MachineFluids.matches(fluid, "GenGas_Argon");
        if (tank == ExoticProcessCore.COOLANT_TANK)
            return (tier != null && tier.tier() >= ReactorTier.ZPM.tier()
                    || ExoticProcessCore.legacy(context.state())
                    && (tier != null || ExoticProcessCatalog.DEPOSITION.equals(machine)))
                    && MachineFluids.matches(fluid, "DistW");
        if (tank < 0 || tank > 1) return false;
        return ExoticProcessCatalog.RECIPES.stream().filter(r -> ExoticProcessCore.acceptsFeed(machine, r))
                .anyMatch(r -> tank < r.fluidInputs().size() && MachineFluids.matches(fluid, r.fluidInputs().get(tank).name()));
    }
    @Override public boolean energyThroughPortsOnly() { return tier != null; }
    @Override public long auxiliaryRate() { return tier == null ? Long.MAX_VALUE : tier.heatLimit(); }
    @Override public boolean acceptsEnergy(MachineBehaviorContext context, EnergyType type,
                                           MachineFace face, long size, long amount) {
        if (size <= 0 || amount <= 0) return false;
        if (tier != null) {
            if (EnergyType.HU.equals(type)) return face == MachineFace.BOTTOM && size <= tier.heatLimit();
            return EnergyType.EU.equals(type) && face == MachineFace.BACK && size <= tier.voltage()
                    && (size > tier.voltage() / 4 || tier == ReactorTier.IV && ExoticProcessCore.legacy(context.state()));
        }
        return EnergyType.EU.equals(type);
    }
    @Override public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return ExoticProcessCore.onUse(context, player, hand);
    }
}

