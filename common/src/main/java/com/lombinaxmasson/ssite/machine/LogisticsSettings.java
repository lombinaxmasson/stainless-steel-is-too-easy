package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.platform.BehaviorState;

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.*;

/** All buttons are bounded operations on the server's current settings. */
public final class LogisticsSettings {
    public static final int MODE = 0, ACTION = 1, PAUSE = 2, ADJUST = 3;
    public static final int FIRST = 0, SECOND = 1, THIRD = 2, PROGRAM = 3, STOPPED = 4, COUNT = 5,
            STATUS = 6, LOCKED = 7, ARMED = 8, SAMPLE_A = 9, SAMPLE_B = 10, SAMPLE_ITEM = 11,
            SENSED = 12, FIELDS = 13;
    public static final int IDLE = 0, WORK = 1, INPUT = 2, OUTPUT = 3, POWER = 4, UNLINKED = 5, DONE = 6,
            READY = 7, CLOSED = 8, DISABLED = 9, TRIPPED = 10;
    public static final String MODE_KEY = "flow.mode", PAUSED = "flow.paused", MOVED = "flow.moved",
            STATE = "flow.status", LATCH = "flow.open", EDGE = "flow.edge", ACTIVE = "flow.active",
            SIGNAL = "flow.signal", FLUID = "flow.filter", TARGET = "flow.target",
            FLUID_A = "flow.a", FLUID_B = "flow.b", ITEM = "flow.item", TRIP = "flow.trip";
    private static final String[] KEYS = {"flow.first", "flow.second", "flow.third"};
    private static final int[] STEPS = {1, 10, 100, 1000, 10000};
    private static final int LIMIT = 1_000_000;

    private LogisticsSettings() {}

    public static int modes(LogisticsDevice device) {
        if (device == PROCESS_INTERLOCK) return 4;
        return device.buffer() || device == LEVEL_VALVE ? 2 : 3;
    }

    public static int mode(LogisticsDevice device, BehaviorState state) {
        return Math.max(0, Math.min(modes(device) - 1, state.getInt(MODE_KEY)));
    }

    public static int fields(LogisticsDevice device) {
        return device == PROCESS_INTERLOCK || device.buffer() || device == LEVEL_VALVE ? 3 : 2;
    }

    public static int step(int column) { return STEPS[column]; }

    public static int initial(LogisticsDevice device, int field) {
        if (device == PROCESS_INTERLOCK) return 0;
        if (device.buffer()) return field == FIRST ? 0 : field == SECOND ? device.capacity : 1000;
        if (device == LEVEL_VALVE) return field == FIRST ? 2000 : field == SECOND ? 4000 : 30;
        if (field == SECOND) return device.rate;
        return device.pump() ? 100 : 2000;
    }

    private static int min(LogisticsDevice device, int field) {
        if (device == PROCESS_INTERLOCK || field == FIRST && (device.buffer() || device == LEVEL_VALVE)) return 0;
        return device.quantum();
    }

    private static int max(LogisticsDevice device, int field) {
        if (device.buffer()) return device.capacity;
        if (device == PROCESS_INTERLOCK) return field == THIRD ? 64 : LIMIT;
        if (device == LEVEL_VALVE) return field == THIRD ? device.rate : LIMIT;
        return field == SECOND ? device.rate : LIMIT;
    }

    public static int value(LogisticsDevice device, BehaviorState state, int field) {
        // Store one above the configured number so an unset key differs from a deliberate zero.
        int stored = state.getInt(KEYS[field]);
        int n = stored <= 0 ? initial(device, field) : stored - 1;
        return clamp(device, field, n);
    }

    private static int clamp(LogisticsDevice device, int field, int n) {
        int bounded = Math.max(min(device, field), Math.min(n, max(device, field)));
        return bounded - bounded % device.quantum();
    }

    public static boolean adjust(LogisticsDevice d, BehaviorState s, int button) {
        if (button < ADJUST || button >= ADJUST + 10 * fields(d)) return false;
        int field = (button - ADJUST) / 10;
        int column = (button - ADJUST) % 10;
        int delta = step(column % 5) * (column < 5 ? -1 : 1);
        if (Math.abs(delta) < d.quantum()) return false;
        int n = clamp(d, field, value(d, s, field) + delta);
        if (d.buffer() || d == LEVEL_VALVE) {
            int gap = d == LEVEL_VALVE ? 1 : 0;
            if (field == FIRST) n = Math.min(n, value(d, s, SECOND) - gap);
            if (field == SECOND) n = Math.max(n, value(d, s, FIRST) + gap);
        }
        if (d.pump() && field == FIRST && s.getBoolean(ACTIVE)) return false;
        set(d, s, field, n);
        return true;
    }

    public static void set(LogisticsDevice device, BehaviorState state, int field, int n) {
        state.setInt(KEYS[field], clamp(device, field, n) + 1);
    }

    public static int quota(int requested, int delivered, int rate) {
        return Math.max(0, Math.min(rate, requested - delivered));
    }

    public static boolean open(boolean wasOpen, int amount, int low, int high, boolean permit) {
        return permit && high > low && (wasOpen ? amount > low : amount >= high);
    }

    public static int drainLimit(int available, int reserve, boolean processPort) {
        return Math.max(0, available - (processPort ? 0 : reserve));
    }
}
