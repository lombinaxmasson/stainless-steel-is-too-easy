package com.lombinaxmasson.ssite.machine.runtime;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class MachineRuntimeTests {
    public static void main(String[] args) {
        MachineMenuDataTests.run();
        stateChanges();
        System.out.println("MachineRuntimeTests: all checks passed.");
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
