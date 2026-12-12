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
    public ExoticProcessBehavior(String machine) { this.machine = machine; }

    @Override public void tick(MachineBehaviorContext context) { ExoticProcessCore.tick(machine, context); }
    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        return ExoticProcessCore.canInsert(machine, slot, stack);
    }
    @Override public boolean canFill(MachineBehaviorContext context, int tank, Fluid fluid) {
        if (tank == ExoticProcessCore.ARGON_TANK)
            return !ExoticProcessCatalog.DIGESTER.equals(machine) && MachineFluids.matches(fluid, "GenGas_Argon");
        if (tank == ExoticProcessCore.COOLANT_TANK)
            return (ExoticProcessCatalog.DEPOSITION.equals(machine) || ExoticProcessCatalog.LARGE_REACTOR.equals(machine))
                    && MachineFluids.matches(fluid, "DistW");
        if (tank < 0 || tank > 1) return false;
        return ExoticProcessCatalog.RECIPES.stream().filter(r -> ExoticProcessCatalog.supports(machine, r))
                .anyMatch(r -> tank < r.fluidInputs().size() && MachineFluids.matches(fluid, r.fluidInputs().get(tank).name()));
    }
    @Override public boolean acceptsEnergy(MachineBehaviorContext context, EnergyType type,
                                           MachineFace face, long size, long amount) {
        if (size <= 0 || amount <= 0) return false;
        if (LargeProcessReactorStructure.MACHINE_TYPE.equals(machine))
            return (EnergyType.EU.equals(type) && face == MachineFace.BACK)
                    || (EnergyType.HU.equals(type) && face == MachineFace.BOTTOM);
        return EnergyType.EU.equals(type);
    }
    @Override public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return ExoticProcessCore.onUse(context, player, hand);
    }
}

