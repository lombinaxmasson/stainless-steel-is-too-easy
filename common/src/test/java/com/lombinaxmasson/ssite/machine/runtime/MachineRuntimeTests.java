package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.SsiteMachines;
import gregtech.api.energy.EnergyType;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.concurrent.atomic.AtomicInteger;

public final class MachineRuntimeTests {
    public static void main(String[] args) {
        MachineMenuDataTests.run();
        stateChanges();
        energyDeclarations();
        System.out.println("MachineRuntimeTests: all checks passed.");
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
