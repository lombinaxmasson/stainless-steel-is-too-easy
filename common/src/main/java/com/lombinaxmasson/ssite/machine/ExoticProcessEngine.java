package com.lombinaxmasson.ssite.machine;

/** Deterministic chamber conditioning and reservation lifecycle, independent of Minecraft. */
public final class ExoticProcessEngine {
    public static final int IDLE = 0, WORKING = 1, NO_ENERGY = 2, INPUT = 3, OUTPUT = 4,
            HEATING = 5, PRESSURE = 6, ARGON = 7, COOLANT = 8, DONE = 9, FROZEN = 10, INVALID = 11,
            NO_HEAT = 12, NO_KU = 13, UNFORMED = 14;
    public static final int AMBIENT_C = 20, ATMOSPHERE_PA = 101_325;

    public static final class State {
        public int batch, progress, temperature = AMBIENT_C, hot = AMBIENT_C, pressure = ATMOSPHERE_PA;
        public boolean done;
    }

    public interface Access {
        /** Reserve all inputs atomically, or return zero without changing any storage. */
        int start();
        /** Last failed start condition: INPUT or OUTPUT. */
        int startStatus();
        boolean commit(ExoticProcessCatalog.Recipe recipe);
        int utilityStatus(String machine);
        boolean consumeEnergy(long amount);
        void consumeUtilities(String machine);
    }

    public static int tick(String machine, State state, Access access) {
        if (state.batch == 0) {
            state.batch = access.start();
            if (state.batch == 0) {
                coast(state);
                return access.startStatus();
            }
            state.progress = 0;
            state.done = false;
        }
        ExoticProcessCatalog.Recipe recipe = ExoticProcessCatalog.recipe(state.batch);
        if (recipe == null || !ExoticProcessCatalog.supports(machine, recipe)) {
            coast(state);
            return INVALID;
        }
        String process = recipe.machine();
        if (state.done) {
            coast(state);
            if (!access.commit(recipe)) return OUTPUT;
            state.batch = 0;
            state.progress = 0;
            state.done = false;
            return DONE;
        }
        int utility = access.utilityStatus(process);
        if (utility != IDLE) {
            coast(state);
            return utility;
        }
        if (!access.consumeEnergy(recipe.euPerTick())) {
            coast(state);
            return NO_ENERGY;
        }
        access.consumeUtilities(process);
        condition(process, state);
        int gate = gate(process, state);
        if (gate != WORKING) return gate;
        if (++state.progress >= recipe.ticks()) state.done = true;
        return WORKING;
    }

    public static int gate(String machine, State state) {
        if (ExoticProcessCatalog.DIGESTER.equals(machine)) {
            if (state.temperature < 180 || state.temperature > 220) return HEATING;
            if (state.pressure < 2_000_000 || state.pressure > 3_000_000) return PRESSURE;
        } else if (ExoticProcessCatalog.SALT.equals(machine)) {
            if (state.temperature < 455) return FROZEN;
            if (state.temperature < 500 || state.temperature > 650) return HEATING;
        } else if (ExoticProcessCatalog.DEPOSITION.equals(machine)) {
            if (state.temperature < 400 || state.temperature > 500 || state.hot < 1100 || state.hot > 1300)
                return HEATING;
            if (state.pressure < 10 || state.pressure > 100) return PRESSURE;
        } else return INVALID;
        return WORKING;
    }

    private static void condition(String machine, State state) {
        if (ExoticProcessCatalog.DIGESTER.equals(machine)) {
            state.temperature = approach(state.temperature, 200, 2);
            state.hot = state.temperature;
            state.pressure = approach(state.pressure, 2_500_000, 10_000);
        } else if (ExoticProcessCatalog.SALT.equals(machine)) {
            state.temperature = approach(state.temperature, 575, 3);
            state.hot = state.temperature;
            state.pressure = ATMOSPHERE_PA;
        } else {
            state.temperature = approach(state.temperature, 450, 2);
            state.hot = approach(state.hot, 1200, 5);
            state.pressure = Math.max(25, state.pressure * 3 / 4);
        }
    }

    /** No wall-clock catch-up: only loaded ticks cool or equalize the chamber. */
    private static void coast(State state) {
        state.temperature = approach(state.temperature, AMBIENT_C, 1);
        state.hot = approach(state.hot, AMBIENT_C, 3);
        state.pressure = approach(state.pressure, ATMOSPHERE_PA, 10_000);
    }

    private static int approach(int from, int to, int step) {
        return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
    }
    private ExoticProcessEngine() {}
}
