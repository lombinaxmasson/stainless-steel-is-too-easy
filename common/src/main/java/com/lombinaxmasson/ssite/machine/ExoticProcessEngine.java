package com.lombinaxmasson.ssite.machine;

/** Deterministic chamber conditioning and reservation lifecycle, independent of Minecraft. */
public final class ExoticProcessEngine {
    public static final int IDLE = 0, WORKING = 1, NO_ENERGY = 2, INPUT = 3, OUTPUT = 4,
            HEATING = 5, PRESSURE = 6, ARGON = 7, COOLANT = 8, DONE = 9, FROZEN = 10, INVALID = 11,
            NO_HEAT = 12, NO_KU = 13, UNFORMED = 14, OUTSIDE = 15;
    public static final int AMBIENT_C = 20, ATMOSPHERE_PA = 101_325;
    private static final int STEP_TICKS = 5, DRIFT_TICKS = 16 * STEP_TICKS;

    public static final class State {
        public int batch, progress, temperature = AMBIENT_C, hot = AMBIENT_C, pressure = ATMOSPHERE_PA;
        public boolean done;
        public int portions = 1;
        // x and y retain the fractional control targets while the chamber coasts during a supply loss.
        public int x, y, dx, dy, cooling, vent, commands, rng, cycle, heatDrift, gasDrift;

        public boolean controlled() {
            return portions >= 4 && (batch == ExoticProcessCatalog.LEACH || batch == ExoticProcessCatalog.TRIAL);
        }

        public boolean external() {
            return controlled() && !done && temperature == targetTemperature() && pressure == targetPressure();
        }

        private int targetTemperature() { return 200 + x / 20; }
        private int targetPressure() { return 2_500_000 + y * 1_250; }

        private void resetControl() {
            x = y = dx = dy = cooling = vent = commands = cycle = heatDrift = gasDrift = 0;
        }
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
        /** Low two bits request cooling and pressure relief, respectively. */
        default int commands() { return 0; }
    }

    public static int tick(String machine, State state, Access access) {
        boolean starting = state.batch == 0;
        if (starting) {
            state.batch = access.start();
            if (state.batch == 0) {
                coast(state);
                return access.startStatus();
            }
            state.progress = 0;
            state.done = false;
            state.resetControl();
        }
        ExoticProcessCatalog.Recipe base = ExoticProcessCatalog.recipe(state.batch);
        // Preserve pre-tier reservations through their final commit, including in the original chambers.
        boolean legacy = !starting && state.portions == 1 && state.batch < ExoticProcessCatalog.TRIAL
                && base != null && ExoticProcessCatalog.supports(machine, base);
        if (!legacy && !ExoticProcessCatalog.canStart(machine, base, state.portions)) {
            if (starting) state.batch = 0;
            coast(state);
            return INVALID;
        }
        ExoticProcessCatalog.Recipe recipe = ExoticProcessCatalog.scaled(base, state.portions);
        String process = recipe.machine();
        if (state.done) {
            coast(state);
            if (!access.commit(recipe)) return OUTPUT;
            state.batch = 0;
            state.progress = 0;
            state.done = false;
            state.resetControl();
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
        if (state.controlled()) return control(state, access);
        condition(process, state);
        int gate = gate(process, state);
        if (gate != WORKING) return gate;
        if (++state.progress >= recipe.ticks()) state.done = true;
        return WORKING;
    }

    /** One signal level per 2 degrees or 50 kPa. Zero is reserved for inactive meters. */
    public static int signal(int offset) {
        return 8 + Math.max(-7, Math.min(7, offset / 40));
    }

    private static int control(State state, Access access) {
        if (!state.external()) {
            state.temperature = approach(state.temperature, state.targetTemperature(), 2);
            state.hot = state.temperature;
            state.pressure = approach(state.pressure, state.targetPressure(), 10_000);
            if (state.temperature != state.targetTemperature()) return HEATING;
            if (state.pressure != state.targetPressure()) return PRESSURE;
        } else {
            state.cycle = (state.cycle + 1) % DRIFT_TICKS;
            if (state.cycle % STEP_TICKS == 0) {
                if (state.cycle == STEP_TICKS) {
                    state.heatDrift = 5 + draw(state, 15);
                    state.gasDrift = 6 + draw(state, 13);
                }
                // Latch the new commands now. The actuators only see the preceding step's commands.
                int next = access.commands() & 3;
                state.cooling = approach(state.cooling, (state.commands & 1) != 0 ? 4 : 0, 1);
                state.vent = approach(state.vent, (state.commands & 2) != 0 ? 4 : 0, 1);
                state.commands = next;
                int dx = state.heatDrift - 6 * state.cooling - state.vent;
                int dy = state.gasDrift - 6 * state.vent + dx / 4;
                state.dx = clamp(state.x + dx) - state.x;
                state.dy = clamp(state.y + dy) - state.y;
                state.x += state.dx;
                state.y += state.dy;
                state.temperature = state.hot = state.targetTemperature();
                state.pressure = state.targetPressure();
                state.progress += points(state.x, state.y);
                if (state.progress >= ExoticProcessCatalog.CONTROL_POINTS) {
                    state.progress = ExoticProcessCatalog.CONTROL_POINTS;
                    state.done = true;
                }
            }
        }
        return points(state.x, state.y) == 0 ? OUTSIDE : WORKING;
    }

    static int points(int x, int y) {
        int distance = Math.max(Math.abs(x), Math.abs(y));
        return distance <= 100 ? 25 : distance <= 240 ? 20 : 0;
    }

    private static int clamp(int offset) { return Math.max(-400, Math.min(400, offset)); }

    private static int draw(State state, int bound) {
        // Intentional unsigned 32-bit wrap. A saved batch must resume the same disturbance sequence.
        state.rng = 1_664_525 * state.rng + 1_013_904_223;
        return (int) ((Integer.toUnsignedLong(state.rng) * bound) >>> 32);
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
