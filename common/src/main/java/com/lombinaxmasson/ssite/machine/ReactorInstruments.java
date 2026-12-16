package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import com.lombinaxmasson.ssite.machine.runtime.MachineControllerBlockEntity;
import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;
import gregtech.api.addon.platform.BehaviorState;
import gregtech.api.machine.MachineCasing;
import gregtech.api.signal.GtSignalCarrier;
import gregtech.content.blockentity.machine.MultiblockPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.Locale;

import static com.lombinaxmasson.ssite.machine.ExoticProcessCore.*;
import static net.minecraft.world.level.block.HorizontalDirectionalBlock.FACING;

/** The casing owns the binding. Instruments carry no durable link to a controller or chunk. */
public final class ReactorInstruments implements MachineBehavior {
    public static final String ID = "reactor_instrument", SIGNAL = "instrument.signal";
    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);

    public enum Mode implements StringRepresentable {
        TEMPERATURE(0), PRESSURE(0), COOLING(1), VENT(2);

        private final int command;

        Mode(int command) { this.command = command; }
        public boolean sensor() { return command == 0; }
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }

    static MachineDefinition definition() {
        return MachineDefinition.builder(MachineCasing.builder(ID, "TungstenSteel").machineType(ID).tier(5).build())
                .gui("ssite:textures/gui/aod_converter.png").signalOutput(true).clientState(SIGNAL).build();
    }

    private static MachineControllerBlockEntity target(Level level, BlockPos pos, Direction front) {
        BlockPos shell = pos.relative(front.getOpposite());
        if (!level.hasChunkAt(shell)) return null;
        var id = BuiltInRegistries.BLOCK.getKey(level.getBlockState(shell).getBlock());
        if (!id.getNamespace().equals("ssite") || !id.getPath().equals(LargeProcessReactorStructure.CASING)
                || !(level.getBlockEntity(shell) instanceof MultiblockPortBlockEntity port)
                || !(port.sensorTarget() instanceof MachineControllerBlockEntity reactor)
                || !reactor.structureFormed() || ReactorTier.of(reactor.machineType()) == null) return null;
        // Exclude tangential and inward-facing mounts, even when the same casing is visible from a corner.
        var axis = reactor.getBlockPos().relative(reactor.getBlockState().getValue(FACING).getOpposite());
        int rise = shell.getY() - axis.getY();
        return (rise == 1 || rise == 2) && axis.above(rise).relative(front).equals(shell) ? reactor : null;
    }

    /** Sample the wire itself at the control step so valve behavior is independent of BE tick order. */
    public static int commands(MachineBehaviorContext context) {
        if (!context.structure().formed()) return 0;
        Level level = context.level();
        BlockPos axis = context.pos().relative(context.facing().getOpposite());
        int result = 0;
        for (Direction front : Direction.Plane.HORIZONTAL) {
            for (int rise = 1; rise <= 2; rise++) {
                BlockPos pos = axis.above(rise).relative(front, 2);
                if (!level.hasChunkAt(pos)) continue;
                var state = level.getBlockState(pos);
                if (!state.hasProperty(MODE) || state.getValue(FACING) != front) continue;
                Mode mode = state.getValue(MODE);
                if (mode.sensor()) continue;
                var owner = target(level, pos, front);
                BlockPos input = pos.relative(front);
                if (owner != null && owner.getBlockPos().equals(context.pos()) && level.hasChunkAt(input)
                        && level.getSignal(input, front) > 0) result |= mode.command;
            }
        }
        return result;
    }

    @Override public void tick(MachineBehaviorContext context) {
        var block = context.level().getBlockState(context.pos());
        Mode mode = block.getValue(MODE);
        var owner = target(context.level(), context.pos(), context.facing());
        BehaviorState reactor = owner == null ? null : owner.state();
        int signal = signal(mode, reactor);
        context.panel().working(signal > 0 || reactor != null && reactor.getBoolean(K_EXTERNAL)
                && (reactor.getLong(K_COMMANDS) & mode.command) != 0);
        if (signal != context.state().getInt(SIGNAL)) {
            context.state().setInt(SIGNAL, signal);
            context.level().updateNeighborsAt(context.pos(), block.getBlock());
        }
    }

    private static int signal(Mode mode, BehaviorState reactor) {
        if (!mode.sensor() || reactor == null || !reactor.getBoolean(K_EXTERNAL)) return 0;
        return ExoticProcessEngine.signal((int) reactor.getLong(mode == Mode.TEMPERATURE ? K_X : K_Y));
    }

    @Override public long gtSignal(MachineBehaviorContext context, Direction side) {
        return side == context.facing().getOpposite() ? context.state().getInt(SIGNAL) * GtSignalCarrier.UNIT : 0;
    }

    @Override public boolean canInsert(MachineBehaviorContext context, int slot, ItemStack stack) { return false; }

    @Override public boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        var level = context.level();
        if (level.isClientSide || !level.mayInteract(player, context.pos())) return true;
        var block = level.getBlockState(context.pos());
        if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty()
                && !player.isSpectator() && player.mayBuild()) {
            context.state().setInt(SIGNAL, 0);
            block = block.cycle(MODE);
            level.setBlock(context.pos(), block, Block.UPDATE_ALL);
        }
        var owner = target(level, context.pos(), context.facing());
        player.displayClientMessage(reading(block.getValue(MODE), owner == null ? null : owner.state()), true);
        return true;
    }

    private static Component reading(Mode mode, BehaviorState reactor) {
        Component name = Component.translatable("ssite.reactor_instrument." + mode.getSerializedName());
        if (reactor == null) return Component.translatable("ssite.reactor_instrument.mount", name);
        Component status = Component.translatable("ssite.exotic.status." + reactor.getLong(K_STATUS));
        boolean external = reactor.getBoolean(K_EXTERNAL);
        if (!mode.sensor()) {
            int command = external && (reactor.getLong(K_COMMANDS) & mode.command) != 0 ? 1 : 0;
            return Component.translatable("ssite.reactor_instrument.valve", name, command,
                    reactor.getLong(mode == Mode.COOLING ? K_COOLING : K_VENT), status);
        }
        boolean temperature = mode == Mode.TEMPERATURE;
        long trend = external ? reactor.getLong(temperature ? K_DX : K_DY) : 0;
        String value = temperature
                ? String.format(Locale.ROOT, "%.2f °C", external ? 200 + reactor.getLong(K_X) * 0.05
                        : (double) reactor.getLong(K_TEMPERATURE))
                : String.format(Locale.ROOT, "%.5f MPa", reactor.getLong(K_PRESSURE) / 1_000_000.0);
        return Component.translatable("ssite.reactor_instrument.reading", name, value,
                trend > 0 ? "↑" : trend < 0 ? "↓" : "→", signal(mode, reactor), status);
    }
}
