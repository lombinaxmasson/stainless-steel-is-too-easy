package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import gregtech.api.addon.platform.AddonTool;
import gregtech.api.addon.platform.BehaviorState;
import gregtech.api.machine.MachineFace;
import gregtech.api.signal.GtSignalCarrier;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
*///?} else {
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
//?}

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.*;
import static com.lombinaxmasson.ssite.machine.LogisticsSettings.*;
import static com.lombinaxmasson.ssite.machine.runtime.LogisticsPort.*;
import static net.minecraft.core.Direction.UP;

/** Meters actual downstream receipts. A partially accepted withdrawal stays in the saved staging tank. */
public final class LogisticsBehavior implements MachineBehavior {
    private final LogisticsDevice device;

    public LogisticsBehavior(LogisticsDevice device) { this.device = device; }
    LogisticsDevice device() { return device; }

    @Override public boolean canInsert(MachineBehaviorContext c, int slot, ItemStack stack) { return false; }

    @Override public void tick(MachineBehaviorContext c) {
        var s = c.state();
        int status = s.getBoolean(PAUSED) ? DISABLED : run(c);
        if (device == PROCESS_INTERLOCK) ProcessMonitor.publish(c, status);
        s.setInt(STATE, status);
        boolean working = status == WORK || status == READY;
        if (device == LEVEL_VALVE) working = s.getBoolean(LATCH);
        if (device.pump() && working) working = (c.level().getGameTime() / 5 & 1) == 0;
        c.panel().working(working);
    }

    private int run(MachineBehaviorContext c) {
        var s = c.state();
        if (device == PROCESS_INTERLOCK) return ProcessMonitor.inspect(c);
        int mode = mode(device, s);
        int first = value(device, s, FIRST), second = value(device, s, SECOND);
        Direction inlet = c.facing().getClockWise();
        Direction outlet = inlet.getOpposite();
        if (device.buffer()) {
            var stored = c.fluids().snapshot(0);
            if (mode == 0 || stored.getAmount() <= first) return stored.isEmpty() ? IDLE : READY;
            return transfer(c, null, neighbor(c, outlet), stored,
                    Math.min(device.rate, stored.getAmount() - first)) > 0 ? WORK : OUTPUT;
        }
        boolean high = c.level().hasNeighborSignal(c.pos());
        boolean pulse = high && !s.getBoolean(EDGE);
        s.setBoolean(EDGE, high);
        if (device == LEVEL_VALVE) return valve(c, inlet, outlet, mode == 0 || high, first, second);
        if (device == BATCH_DIVERTER && pulse) s.setInt(MOVED, 0);
        if (device.pump()) {
            if (mode == 2 && pulse && !s.getBoolean(ACTIVE)) start(s);
            if (mode != 0 && !s.getBoolean(ACTIVE)) return s.getInt(MOVED) >= first ? DONE : IDLE;
            if (c.energy().mainStored() < device.power) return POWER;
        }
        int limit = device.pump() && mode != 0 ? quota(first, s.getInt(MOVED), second) : second;
        IFluidHandler source = neighbor(c, inlet);
        var feed = preview(c, source, limit);
        if (feed.isEmpty()) {
            if (device == BATCH_DIVERTER && mode == 0 && s.getInt(MOVED) >= first) return DONE;
            return INPUT;
        }
        if (device == BATCH_DIVERTER) return split(c, source, outlet, feed, mode, first, limit);
        int moved = transfer(c, source, neighbor(c, outlet), feed, limit);
        if (moved == 0) return OUTPUT;
        c.energy().consumeMain(device.power);
        int total = (int) Math.min(Integer.MAX_VALUE, (long) s.getInt(MOVED) + moved);
        s.setInt(MOVED, total);
        if (mode != 0 && total >= first) s.setBoolean(ACTIVE, false);
        return WORK;
    }

    private int valve(MachineBehaviorContext c, Direction inlet, Direction outlet, boolean permit, int low, int high) {
        var source = neighbor(c, inlet);
        var s = c.state();
        // A dedicated source tank is both the measurement point and the withdrawal boundary.
        boolean linked = source != null && source.getTanks() == 1;
        int level = linked ? source.getFluidInTank(0).getAmount() : 0;
        // Fluid already withdrawn belongs to this release, even if the source just reached the low mark.
        int pending = c.fluids().snapshot(0).getAmount();
        if (pending > 0 && permit && linked) {
            var staged = c.fluids().snapshot(0);
            return transfer(c, null, neighbor(c, outlet), staged, Math.min(pending, value(device, s, THIRD))) > 0
                    ? WORK : OUTPUT;
        }
        boolean release = open(s.getBoolean(LATCH), level, low, high, permit && linked);
        s.setBoolean(LATCH, release);
        if (!linked) return UNLINKED;
        if (!release) return CLOSED;
        int limit = Math.min(level - low, value(device, s, THIRD));
        var feed = preview(c, source, limit);
        if (feed.isEmpty()) return INPUT;
        return transfer(c, source, neighbor(c, outlet), feed, limit) > 0 ? WORK : OUTPUT;
    }

    private int split(MachineBehaviorContext c, IFluidHandler source, Direction outlet, FluidStack feed,
                      int mode, int target, int rate) {
        var s = c.state();
        var primary = neighbor(c, UP);
        int due;
        if (mode == 1) {
            if (primary == null || primary.getTanks() != 1) return UNLINKED;
            var stored = primary.getFluidInTank(0);
            if (!stored.isEmpty() && stored.getFluid() != feed.getFluid()) return OUTPUT;
            due = quota(target, stored.getAmount(), rate);
        } else {
            due = mode == 2 ? rate : quota(target, s.getInt(MOVED), rate);
        }
        int sent = transfer(c, source, primary, feed, due);
        if (sent > 0) s.setInt(MOVED, (int) Math.min(Integer.MAX_VALUE, (long) s.getInt(MOVED) + sent));
        // A short write in either metered mode leaves the order outstanding, even if the bypass is open.
        if (sent == 0 && (due == 0 || mode == 2)) {
            sent = transfer(c, source, neighbor(c, outlet), feed, rate);
        }
        return sent > 0 ? WORK : OUTPUT;
    }

    private static FluidStack preview(MachineBehaviorContext c, IFluidHandler source, int limit) {
        var staged = c.fluids().snapshot(0);
        if (!staged.isEmpty() || source == null || limit <= 0) return staged;
        var stack = source.drain(limit, IFluidHandler.FluidAction.SIMULATE);
        return plain(stack) ? stack : FluidStack.EMPTY;
    }

    private int transfer(MachineBehaviorContext c, IFluidHandler source, IFluidHandler destination,
                         FluidStack feed, int limit) {
        if (destination == null || limit <= 0 || feed.isEmpty()) return 0;
        var offer = feed.copy();
        offer.setAmount(Math.min(limit, feed.getAmount()));
        int quantity = Math.min(offer.getAmount(), destination.fill(offer, IFluidHandler.FluidAction.SIMULATE));
        // Complete a partially accepted stroke before rounding the next withdrawal.
        if (c.fluids().snapshot(0).isEmpty() || feed.getAmount() % device.quantum() == 0)
            quantity -= quantity % device.quantum();
        if (quantity <= 0) return 0;
        if (c.fluids().snapshot(0).isEmpty()) {
            if (source == null) return 0;
            offer.setAmount(quantity);
            var drained = source.drain(offer, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty()) return 0;
            if (c.fluids().fill(0, drained, false) != drained.getAmount())
                throw new IllegalStateException("Source exceeded the requested flow");
            if (drained.getFluid() != feed.getFluid()) return 0;
            quantity = Math.min(quantity, drained.getAmount());
        }
        var staged = c.fluids().drain(0, quantity, true);
        int moved = Math.min(quantity, destination.fill(staged, IFluidHandler.FluidAction.EXECUTE));
        if (moved > 0) c.fluids().drain(0, moved, false);
        return Math.max(0, moved);
    }

    private static void start(BehaviorState s) {
        s.setInt(MOVED, 0);
        s.setBoolean(ACTIVE, true);
    }

    boolean button(MachineBehaviorContext c, int id) {
        var s = c.state();
        if (id == PAUSE) {
            s.setBoolean(PAUSED, !s.getBoolean(PAUSED));
            s.setBoolean(LATCH, false);
            s.setBoolean(EDGE, c.level().hasNeighborSignal(c.pos()));
            return true;
        }
        if (id == MODE) {
            s.setInt(MODE_KEY, (mode(device, s) + 1) % modes(device));
            s.setBoolean(ACTIVE, false);
            s.setBoolean(LATCH, false);
            s.setBoolean(TRIP, false);
            s.setBoolean(EDGE, c.level().hasNeighborSignal(c.pos()));
            s.setInt(MOVED, 0);
            return true;
        }
        if (id != ACTION) return adjust(device, s, id);
        if (device.pump()) {
            if (mode(device, s) != 1 || s.getBoolean(ACTIVE)) return false;
            start(s);
        } else if (device.buffer()) {
            String fluid = s.getString(FLUID);
            if (fluid.isEmpty() && c.fluids().snapshot(0).isEmpty()) return false;
            s.setString(FLUID, fluid.isEmpty() ? LogisticsPort.id(c.fluids().snapshot(0)) : "");
        } else if (device == PROCESS_INTERLOCK) {
            if (mode(device, s) == 3) {
                s.setBoolean(TRIP, false);
                return true;
            }
            return ProcessMonitor.learn(c);
        } else if (device == LEVEL_VALVE) {
            s.setBoolean(LATCH, false);
        } else {
            s.setInt(MOVED, 0);
        }
        return true;
    }

    int display(MachineBehaviorContext c, int index) {
        var s = c.state();
        return switch (index) {
            case FIRST, SECOND, THIRD -> index < fields(device) ? value(device, s, index) : 0;
            case PROGRAM -> mode(device, s);
            case STOPPED -> s.getBoolean(PAUSED) ? 1 : 0;
            case STATUS -> s.getInt(STATE);
            case COUNT -> s.getInt(MOVED);
            case LOCKED -> s.getString(FLUID).isEmpty() ? 0 : 1;
            case ARMED -> s.getBoolean(ACTIVE) ? 1 : 0;
            case SAMPLE_A, SAMPLE_B, SAMPLE_ITEM -> ProcessMonitor.sample(s, index);
            case SENSED -> {
                if (device != LEVEL_VALVE && !(device == BATCH_DIVERTER && mode(device, s) == 1)) yield -1;
                var measured = neighbor(c, device == LEVEL_VALVE ? c.facing().getClockWise() : UP);
                yield measured == null || measured.getTanks() != 1 ? -1 : measured.getFluidInTank(0).getAmount();
            }
            default -> 0;
        };
    }

    @Override public boolean onTool(MachineBehaviorContext c, AddonTool tool, Player player, InteractionHand hand,
                                    MachineFace face) {
        if (tool != AddonTool.SCREWDRIVER || player.isSpectator() || !player.mayBuild()) return false;
        if (!c.level().isClientSide) {
            button(c, MODE);
            player.displayClientMessage(Component.translatable("ssite.flow." + device.family() + ".mode."
                    + mode(device, c.state())), true);
        }
        return true;
    }

    @Override public boolean onUse(MachineBehaviorContext c, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) return false;
        var s = c.state();
        int amount = c.fluids().tanks() == 0 ? 0 : c.fluids().snapshot(0).getAmount();
        player.displayClientMessage(Component.translatable("ssite.flow.report",
                Component.translatable("ssite.flow.status." + s.getInt(STATE)), amount, s.getInt(MOVED)), false);
        return true;
    }

    @Override public long gtSignal(MachineBehaviorContext c, Direction side) {
        return side == c.facing().getOpposite() ? c.state().getInt(SIGNAL) * GtSignalCarrier.UNIT : 0;
    }
}
