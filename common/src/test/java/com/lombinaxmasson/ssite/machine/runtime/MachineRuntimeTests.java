package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.SsiteMachines;
import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import gregtech.api.energy.EnergyType;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicInteger;

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.*;
import static com.lombinaxmasson.ssite.machine.LogisticsSettings.*;

public final class MachineRuntimeTests {
    public static void main(String[] args) {
        MachineMenuDataTests.run();
        stateChanges();
        energyDeclarations();
        logistics();
        System.out.println("MachineRuntimeTests: all checks passed.");
    }

    private static void logistics() {
        var definitions = SsiteMachines.machineDefinitions().stream()
                .collect(Collectors.toMap(machine -> machine.casing().machineType(), machine -> machine));
        for (var device : LogisticsDevice.values()) {
            var def = definitions.get(device.id);
            assert def != null && LogisticsDevice.find(device.id) == device;
            assert def.fluids().size() == (device == PROCESS_INTERLOCK ? 0 : 1);
            assert def.signalOutput() == (device == PROCESS_INTERLOCK);
            if (device.pump()) {
                assert def.energy().type().equals(device == METERING_PUMP_TITANIUM ? EnergyType.EU : EnergyType.RU);
                assert def.capacity() == device.power;
            } else assert def.energy() == null;
            var state = new MachineState(List.of(), () -> {});
            assert !adjust(device, state, -1) && !adjust(device, state, ADJUST + fields(device) * 10);
            for (int i = 0; i < fields(device); i++) {
                assert value(device, state, i) == initial(device, i);
            }
        }
        var state = new MachineState(List.of(), () -> {});
        assert !adjust(METERING_PUMP_BRONZE, state, ADJUST);
        assert adjust(METERING_PUMP_BRONZE, state, ADJUST + 1);
        assert value(METERING_PUMP_BRONZE, state, FIRST) == 90;
        state.setBoolean(ACTIVE, true);
        assert !adjust(METERING_PUMP_BRONZE, state, ADJUST + 6);
        set(LEVEL_VALVE, state, FIRST, 0);
        assert value(LEVEL_VALVE, state, FIRST) == 0;
        assert adjust(LEVEL_VALVE, state, ADJUST + 9);
        assert value(LEVEL_VALVE, state, FIRST) == 3999;
        assert adjust(LEVEL_VALVE, state, ADJUST + 14);
        assert value(LEVEL_VALVE, state, SECOND) == 4000;
        assert !open(false, 3999, 2000, 4000, true);
        assert open(false, 4000, 2000, 4000, true);
        assert open(true, 2001, 2000, 4000, true);
        assert !open(true, 2000, 2000, 4000, true);
        assert !open(true, 5000, 2000, 4000, false);
        assert quota(2000, 1950, 1000) == 50 && quota(2000, 2100, 1000) == 0;
        assert drainLimit(2550, 2000, false) == 550 && drainLimit(2000, 2000, false) == 0;
        assert drainLimit(2000, 2000, true) == 2000;
        assert adjust(PROCESS_BUFFER_LARGE, state, ADJUST + 9);
        assert value(PROCESS_BUFFER_LARGE, state, FIRST) == 4000;
        set(PROCESS_INTERLOCK, state, THIRD, 99);
        assert value(PROCESS_INTERLOCK, state, THIRD) == 64;
    }

    private static void energyDeclarations() {
        var definitions = SsiteMachines.machineDefinitions().stream()
                .collect(Collectors.toMap(machine -> machine.casing().machineType(), machine -> machine));
        for (var id : List.of("cleanroom_controller", "fiber_status_probe")) {
            var machine = definitions.get(id);
            assert machine.energy() == null && machine.auxiliary() == null && !machine.emitsEnergy() : id;
            assert machine.capacity() == 0 : id;
        }

        var generators = Map.of("fluidized_bed_combustor", 576_000, "irradiation_reactor", 8_000,
                "fuel_reactor", 128_000, "air_reactor", 64_000);
        generators.forEach((id, capacity) -> {
            var machine = definitions.get(id);
            assert machine.energy() == null && machine.energyFaces().isEmpty() : id;
            assert machine.auxiliary().type().equals(EnergyType.KU) && !machine.auxiliaryFaces().isEmpty() : id;
            assert machine.output().type().equals(EnergyType.HU) && machine.capacity() == capacity : id;
        });

        var wind = definitions.get("wind_turbine");
        assert wind.energy() == null && wind.output().type().equals(EnergyType.RU);
        long packet = wind.output().maxSize();
        assert wind.capacity() == 2 * packet - 1;
        assert BehaviorEnergyRules.finishTick(packet - 1, wind.capacity(), 0) == packet - 1;
    }

    private static void stateChanges() {
        var changes = new AtomicInteger();
        var state = new MachineState(List.of("count", "active"), changes::incrementAndGet);
        state.setInt("count", 300);
        state.setLong("time", 1L << 40);
        state.setBoolean("active", true);
        state.setString("status", "running");
        assert changes.get() == 4 && state.consumeClientChanges();

        state.setInt("count", 300);
        state.setLong("time", 1L << 40);
        state.setBoolean("active", true);
        state.setString("status", new String("running"));
        assert changes.get() == 4 && !state.consumeClientChanges();

        state.setString("status", "idle");
        assert changes.get() == 5 && !state.consumeClientChanges();
        state.setBoolean("active", false);
        assert changes.get() == 6 && state.consumeClientChanges();

        var panel = new MachinePanelState(1, 0, changes::incrementAndGet);
        panel.setToggle(0, false);
        panel.setToggle(0, true);
        panel.setToggle(0, true);
        assert changes.get() == 7 && panel.toggle(0);
    }
}
