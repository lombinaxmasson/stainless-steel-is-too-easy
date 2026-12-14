package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import gregtech.api.machine.MachineFace;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
*///?} else {
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
//?}

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.*;
import static com.lombinaxmasson.ssite.machine.LogisticsSettings.*;

/** The only externally accessible tank of a logistics device. Controlled outputs push. */
final class LogisticsPort implements IFluidHandler {
    private final MachineBehaviorContext context;
    private final LogisticsDevice device;
    private final MachineFace side;

    LogisticsPort(MachineBehaviorContext context, LogisticsDevice device, MachineFace side) {
        this.context = context;
        this.device = device;
        this.side = side;
    }

    static IFluidHandler neighbor(MachineBehaviorContext c, Direction direction) {
        var pos = c.pos().relative(direction);
        if (!c.level().hasChunkAt(pos)) return null;
//? if >=1.21.1 {
/*        return c.level().getCapability(Capabilities.FluidHandler.BLOCK, pos, direction.getOpposite());
*///?} else {
        var target = c.level().getBlockEntity(pos);
        return target == null ? null : target.getCapability(ForgeCapabilities.FLUID_HANDLER, direction.getOpposite())
                .resolve().orElse(null);
//?}
    }

    // MachineTanks serializes fluid identity and amount only. Never strip a container's extra data.
    static boolean plain(FluidStack stack) {
        if (stack == null || stack.isEmpty()) return false;
//? if >=1.21.1 {
/*        return stack.getComponentsPatch().isEmpty();
*///?} else {
        return !stack.hasTag();
//?}
    }

    static String id(FluidStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString();
    }

    @Override public int getTanks() { return 1; }
    @Override public FluidStack getFluidInTank(int index) {
        return index == 0 ? context.fluids().snapshot(0) : FluidStack.EMPTY;
    }
    @Override public int getTankCapacity(int index) {
        return index == 0 ? context.fluids().capacity(0) : 0;
    }

    @Override public boolean isFluidValid(int index, FluidStack stack) {
        if (index != 0 || !plain(stack) || device == LEVEL_VALVE) return false;
        if (side != null && side != MachineFace.LEFT && !(device.buffer() && side == MachineFace.TOP)) return false;
        var lock = context.state().getString(FLUID);
        return lock.isEmpty() || lock.equals(id(stack));
    }

    @Override public int fill(FluidStack stack, FluidAction action) {
        var state = context.state();
        if (state.getBoolean(PAUSED) || !isFluidValid(0, stack)) return 0;
        int limit = device.buffer() ? value(device, state, SECOND) : device.rate;
        if (device.pump()) {
            limit = value(device, state, SECOND);
            if (mode(device, state) != 0) {
                if (!state.getBoolean(ACTIVE)) return 0;
                limit = quota(value(device, state, FIRST), state.getInt(MOVED), limit);
            }
        }
        int room = limit - getFluidInTank(0).getAmount();
        int accepted = Math.min(room, stack.getAmount());
        if (accepted < device.quantum()) return 0;
        var offer = stack.copy();
        offer.setAmount(accepted - accepted % device.quantum());
        return context.fluids().fill(0, offer, action.simulate());
    }

    @Override public FluidStack drain(FluidStack requested, FluidAction action) {
        if (!plain(requested) || requested.getFluid() != getFluidInTank(0).getFluid()) return FluidStack.EMPTY;
        return drain(requested.getAmount(), action);
    }

    @Override public FluidStack drain(int amount, FluidAction action) {
        if (!device.buffer() || amount <= 0 || context.state().getBoolean(PAUSED)) return FluidStack.EMPTY;
        if (side != null && side != MachineFace.BOTTOM && side != MachineFace.RIGHT) return FluidStack.EMPTY;
        int allowed = drainLimit(getFluidInTank(0).getAmount(), value(device, context.state(), FIRST),
                side == MachineFace.BOTTOM);
        return context.fluids().drain(0, Math.min(amount, allowed), action.simulate());
    }
}
