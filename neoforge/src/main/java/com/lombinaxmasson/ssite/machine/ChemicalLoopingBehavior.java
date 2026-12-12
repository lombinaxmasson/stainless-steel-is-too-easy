package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** The fuel bed uses the loader's block fluid capability on its right side. */
public final class ChemicalLoopingBehavior {
    private ChemicalLoopingBehavior() {}

    static boolean hasFluidReceiver(MachineBehaviorContext context) {
        return receiver(context) != null;
    }

    static int pushTank(MachineBehaviorContext context, int tank, int amount) {
        if (context.level().isClientSide || amount <= 0) return 0;
        IFluidHandler target = receiver(context);
        if (target == null) return 0;
        FluidStack stack = context.fluids().drain(tank, amount, true);
        if (stack.isEmpty()) return 0;
        int accepted = target.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (accepted <= 0) return 0;
        context.fluids().drain(tank, accepted, false);
        return accepted;
    }

    private static IFluidHandler receiver(MachineBehaviorContext context) {
        Direction side = context.facing().getClockWise();
        BlockPos target = context.pos().relative(side);
        if (!context.level().hasChunkAt(target)) return null;
        return context.level().getCapability(Capabilities.FluidHandler.BLOCK, target, side.getOpposite());
    }
}
