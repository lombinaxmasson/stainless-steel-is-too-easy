package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.material.PowderManufacturingMaterials;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class PowderBedBehavior implements MachineBehavior {
    @Override
    public void tick(MachineBehaviorContext context) {
        PowderBedCore.tick(context);
    }

    @Override
    public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) {
        if (slot == PowderBedCore.POWDER_SLOT) {
            return PowderBedCore.matches(stack, PowderBedCore.POWDER_PREFIX,
                    PowderManufacturingMaterials.ALLOY);
        }
        if (slot == PowderBedCore.MODULE_SLOT) {
            return PowderBedCore.matches(stack, PowderBedCore.MODULE_PREFIX,
                    PowderBedCore.MODULE_MATERIAL);
        }
        if (slot == PowderBedCore.COOLING_SLOT) {
            return PowderBedCore.matches(stack, PowderBedCore.COOLING_PREFIX,
                    PowderManufacturingMaterials.ALLOY);
        }
        return false;
    }

    @Override
    public boolean canFill(MachineBehaviorContext context, int tank, Fluid fluid) {
        return tank == PowderBedCore.ARGON_TANK && MachineFluids.matches(fluid, "GenGas_Argon");
    }

    @Override
    public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        return PowderBedCore.onUse(context, player, hand);
    }
}
