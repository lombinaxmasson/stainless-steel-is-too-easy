package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import gregtech.api.addon.platform.BehaviorState;
import gregtech.content.blockentity.machine.BasicMachineBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.PROCESS_INTERLOCK;
import static com.lombinaxmasson.ssite.machine.LogisticsSettings.*;

/** Read-only permissive. Never changes the observed machine's own manual switch or covers. */
final class ProcessMonitor {
    private ProcessMonitor() {}

    private static BlockEntity target(MachineBehaviorContext c) {
        var pos = c.pos().relative(c.facing().getOpposite());
        if (!c.level().hasChunkAt(pos)) return null;
        var be = c.level().getBlockEntity(pos);
        return be == null || be.isRemoved() ? null : be;
    }

    private static String id(BlockEntity target) {
        return BuiltInRegistries.BLOCK.getKey(target.getBlockState().getBlock()).toString();
    }

    // Samples are registry names only. Copying a stack into behavior storage would drop a duplicate on break.
    static boolean learn(MachineBehaviorContext c) {
        var s = c.state();
        if (!s.getString(TARGET).isEmpty()) {
            for (String key : new String[]{TARGET, FLUID_A, FLUID_B, ITEM}) s.setString(key, "");
            for (int i = 0; i < 3; i++) set(PROCESS_INTERLOCK, s, i, 0);
            return true;
        }
        var be = target(c);
        if (!(be instanceof BasicMachineBlockEntity machine) || machine.recipeMap() == null) return false;
        int captured = 0;
        for (var tank : machine.getTanksInput()) {
            var fluid = tank.getFluid();
            if (fluid.isEmpty() || LogisticsPort.id(fluid).equals(s.getString(FLUID_A))) continue;
            s.setString(captured == 0 ? FLUID_A : FLUID_B, LogisticsPort.id(fluid));
            set(PROCESS_INTERLOCK, s, captured, fluid.getAmount());
            if (++captured == 2) break;
        }
        for (int i = 0; i < machine.recipeMap().mInputItemsCount; i++) {
            var stack = machine.inventory().getStackInSlot(i);
            if (stack.isEmpty()) continue;
            s.setString(ITEM, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            set(PROCESS_INTERLOCK, s, THIRD, stack.getCount());
            captured++;
            break;
        }
        if (captured == 0) return false;
        s.setString(TARGET, id(machine));
        return true;
    }

    static int sample(BehaviorState s, int index) {
        String name = s.getString(index == SAMPLE_ITEM ? ITEM : index == SAMPLE_A ? FLUID_A : FLUID_B);
        var key = ResourceLocation.tryParse(name);
        if (key == null) return 0;
        if (index == SAMPLE_ITEM) return BuiltInRegistries.ITEM.getId(BuiltInRegistries.ITEM.get(key));
        return BuiltInRegistries.FLUID.getId(BuiltInRegistries.FLUID.get(key));
    }

    static int inspect(MachineBehaviorContext c) {
        var s = c.state();
        int status = read(c);
        if (mode(PROCESS_INTERLOCK, s) == 3) {
            if (fault(status)) s.setBoolean(TRIP, true);
            else if (s.getBoolean(TRIP)) return TRIPPED;
        }
        return status;
    }

    private static boolean fault(int status) {
        return status == POWER || status == OUTPUT || status == UNLINKED;
    }

    private static int read(MachineBehaviorContext c) {
        var s = c.state();
        var be = target(c);
        if (be == null || !s.getString(TARGET).isEmpty() && !s.getString(TARGET).equals(id(be))) return UNLINKED;
        if (be instanceof MachineBlockEntity addon) {
            if (LogisticsDevice.find(addon.machineType()) != null) return UNLINKED;
            boolean working = addon.getBlockState().getValue(MachineBlock.LIT);
            int input = 0;
            var def = addon.declaration();
            for (int i = 0; i < def.fluids().size(); i++) {
                var stack = addon.fluids().getFluidInTank(i);
                if (def.fluids().get(i).role() == MachineDefinition.SlotRole.OUTPUT) {
                    if (!stack.isEmpty()) return OUTPUT;
                } else if (!working && input < 2 && stack.getAmount() < value(PROCESS_INTERLOCK, s, input++)) return INPUT;
            }
            if (!working && (input < 1 && value(PROCESS_INTERLOCK, s, FIRST) > 0
                    || input < 2 && value(PROCESS_INTERLOCK, s, SECOND) > 0)) return INPUT;
            int count = -1;
            for (int i = 0; i < def.items().size(); i++) {
                var item = addon.inventory().getStackInSlot(i);
                if (def.items().get(i).role() == MachineDefinition.SlotRole.OUTPUT) {
                    if (!item.isEmpty()) return OUTPUT;
                } else if (count < 0) count = item.getCount();
            }
            if (working) return WORK;
            return Math.max(0, count) < value(PROCESS_INTERLOCK, s, THIRD) ? INPUT : READY;
        }
        if (!(be instanceof BasicMachineBlockEntity machine) || machine.recipeMap() == null) return UNLINKED;
        if (machine.isEnergyOverloaded() || machine.isEnergyInsufficient()) return POWER;
        var map = machine.recipeMap();
        // Require clear outputs before the next batch, even if the preceding product could stack.
        for (int i = 0; i < map.mOutputItemsCount; i++) {
            if (!machine.inventory().getStackInSlot(map.mInputItemsCount + i).isEmpty()) return OUTPUT;
        }
        for (var tank : machine.getTanksOutput()) if (tank.getAmount() > 0) return OUTPUT;
        if (machine.recipeDetails() != null) return WORK;
        var tanks = machine.getTanksInput();
        for (int i = 0; i < 2; i++) {
            int need = value(PROCESS_INTERLOCK, s, i);
            if (need == 0) continue;
            String match = s.getString(i == 0 ? FLUID_A : FLUID_B);
            long found = 0;
            for (int j = 0; j < tanks.length; j++) {
                if (match.isEmpty() ? i == j : match.equals(LogisticsPort.id(tanks[j].getFluid())))
                    found += tanks[j].getAmount();
            }
            if (found < need) return INPUT;
        }
        String item = s.getString(ITEM);
        int count = 0;
        for (int i = 0; i < map.mInputItemsCount; i++) {
            ItemStack stack = machine.inventory().getStackInSlot(i);
            if (item.isEmpty() ? i == 0 : item.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()))
                count += stack.getCount();
        }
        return count < value(PROCESS_INTERLOCK, s, THIRD) ? INPUT : READY;
    }

    static void publish(MachineBehaviorContext c, int status) {
        var s = c.state();
        boolean ready = status == READY || status == WORK;
        boolean on = switch (mode(PROCESS_INTERLOCK, s)) {
            case 1 -> status == READY && !s.getBoolean(EDGE);
            case 2 -> fault(status);
            default -> ready;
        };
        s.setBoolean(EDGE, status == READY);
        int signal = on ? 15 : 0;
        int old = s.getInt(SIGNAL);
        s.setInt(SIGNAL, signal);
        var state = c.level().getBlockState(c.pos());
        int lamp = switch (status) {
            case READY, WORK -> 1;
            case INPUT -> 2;
            case OUTPUT -> 3;
            case DISABLED -> 0;
            default -> 4;
        };
        if (state.getValue(LogisticsBlock.LAMP) != lamp)
            c.level().setBlock(c.pos(), state.setValue(LogisticsBlock.LAMP, lamp), 3);
        else if (old != signal) c.level().updateNeighborsAt(c.pos(), state.getBlock());
    }
}
