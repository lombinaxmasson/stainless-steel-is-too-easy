package com.lombinaxmasson.ssite.machine;

import java.util.HashSet;
import java.util.List;

/** Exercises the production chamber engine with deterministic resource and storage boundaries. */
public final class ExoticProcessTests {
    private static int checks;

    public static void main(String[] args) {
        machineDeclarations();
        tieredCharges();
        legacyReservations();
        controlBoundaries();
        controlTiming();
        controlRecovery();
        controlSamples();
        pressureWindow();
        saltFreezeAndResume();
        depositionUtilitiesAndVacuum();
        persistenceAndBlockedCommit();
        blockedStart();
        invalidSavedRecipe();
        catalogLedger();
        System.out.println("ExoticProcessTests: " + checks + " checks passed.");
    }

    private static void machineDeclarations() {
        var machines = ExoticProcessMachines.machineDefinitions();
        check(machines.size() == 7, "the three chambers and four graded reactors have machine definitions");
        for (var machine : machines) {
            String type = machine.casing().machineType();
            ReactorTier tier = ReactorTier.of(type);
            check(machine.items().size() == 4 && machine.fluids().size() == 6,
                    "the declared storage matches the batch adapter's slot indices");
            if (tier != null) {
                check(machine.guiWidth() == LargeProcessReactorPanel.WIDTH
                                && machine.guiHeight() == LargeProcessReactorPanel.HEIGHT,
                        "the large reactor reserves its panel and inventory space");
                int rightWing = machine.guiWidth() - LargeProcessReactorPanel.WING;
                for (int i = 0; i < 2; i++) {
                    check(machine.items().get(i).x() + 16 <= LargeProcessReactorPanel.WING
                                    && machine.items().get(i + 2).x() > rightWing,
                            "solid feed and output remain on opposite wings");
                    check(machine.fluids().get(i).x() + 18 <= LargeProcessReactorPanel.WING
                                    && machine.fluids().get(i + 2).x() >= rightWing,
                            "process tanks follow their corresponding solid slots");
                    var utility = machine.fluids().get(i + 4);
                    check(utility.x() >= LargeProcessReactorPanel.WING && utility.x() + 18 <= rightWing
                                    && utility.y() + 54 <= LargeProcessReactorPanel.BAR_Y,
                            "utility tanks stay above the full progress bar");
                }
                check(LargeProcessReactorPanel.BAR_Y + LargeProcessReactorPanel.BAR_HEIGHT <= LargeProcessReactorPanel.KEYS_Y
                                && LargeProcessReactorPanel.KEYS_Y + 18 < machine.playerInventoryY() - 1,
                        "the batch controls fit between the bar and player slots");
                check(LargeProcessReactorPanel.BAR_X + 4 * 18 <= LargeProcessReactorPanel.BATCH_X
                                && LargeProcessReactorPanel.BATCH_X + LargeProcessReactorPanel.BATCH_WIDTH <= rightWing,
                        "the parallel selector leaves all four keys and the output wing clear");
                check(machine.recipeMaps().equals(List.of(ExoticProcessCatalog.map(type)))
                                && ExoticProcessMachines.table(type) != null,
                        "each controller exposes only its own tier's charges");
                check(machine.casing().tier() == tier.tier() && !machine.energy().anyPacket()
                                && machine.energy().rangeMax() == tier.voltage()
                                && machine.energy().rangeMin() == (tier == ReactorTier.IV ? 1 : tier.voltage() / 4 + 1),
                        "packet ranges allow line loss and reserve compatibility for the original controller");
                check(machine.auxiliary().rangeMax() == tier.heatLimit()
                                && machine.auxiliary().capacity() >= 2 * tier.heatLimit(),
                        "the heat buffer has room for two ticks at the rated throughput");
            } else {
                check(machine.guiWidth() == 176 && machine.guiHeight() == 166,
                        "the single chamber uses the standard inventory geometry");
                check(machine.recipeMaps().equals(ExoticProcessCatalog.SALT.equals(type)
                                ? List.of(ExoticProcessCatalog.map(type)) : List.of()),
                        "only the standalone salt reactor advertises new batches");
            }
        }
    }

    private static void tieredCharges() {
        int[][] limits = {
                {0, 0, 4, 4, 0, 4},
                {4, 0, 8, 8, 0, 4},
                {8, 0, 16, 16, 4, 4},
                {16, 4, 16, 16, 8, 4}
        };
        int[] eu = {20_480, 327_680, 5_120, 5_120, 81_920, 5_120};
        int[] hu = {6_144, 24_576, 3_072, 3_072, 12_288, 3_072};
        int[] ku = {1_536, 0, 0, 0, 0, 768};
        for (int index = 0; index < ExoticProcessCatalog.RECIPES.size(); index++) {
            var base = ExoticProcessCatalog.recipe(index + 1);
            for (String type : ExoticProcessCatalog.MACHINES) {
                check(ExoticProcessCatalog.canStart(type, base, 1)
                                == (ExoticProcessCatalog.SALT.equals(type) && (index == 2 || index == 3)),
                        "single chambers only start one-portion carrier-salt batches");
                check(!ExoticProcessCatalog.canStart(type, base, 4), "small chambers cannot start bulk batches");
            }
            for (ReactorTier tier : ReactorTier.values()) {
                check(ReactorTier.of(tier.type()) == tier, "a registered machine resolves its exact tier");
                for (int size : new int[]{0, 1, 2, 4, 6, 8, 12, 16, 32}) {
                    boolean legal = (size == 4 || size == 8 || size == 16) && size <= limits[tier.ordinal()][index];
                    check(ExoticProcessCatalog.canStart(tier.type(), base, size) == legal,
                            "tier and selected size bound every recipe including the water trial");
                    if (!legal) continue;
                    var charge = ExoticProcessCatalog.scaled(base, size);
                    check(charge.ticks() == ExoticProcessCatalog.scaled(base, 4).ticks(),
                            "higher parallel counts keep the same processing duration");
                    check(charge.euPerTick() == eu[index] * size / 4
                                    && ExoticProcessCatalog.heat(base, size) == hu[index] * size / 4
                                    && ExoticProcessCatalog.kinetic(base, size) == ku[index] * size / 4,
                            "consumption scales with the selected charge independently of the controller");
                    check(charge.euPerTick() <= tier.voltage() && ExoticProcessCatalog.heat(base, size) <= tier.heatLimit()
                                    && ExoticProcessCatalog.kinetic(base, size) <= tier.kineticLimit(),
                            "the rated inlets can supply each legal charge");
                    completeRecipe(new Rig(index + 1, tier.type(), size));
                }
            }
        }
        completeRecipe(new Rig(3, ExoticProcessCatalog.SALT, 1));
        completeRecipe(new Rig(4, ExoticProcessCatalog.SALT, 1));
        var deposition = ExoticProcessCatalog.scaled(ExoticProcessCatalog.recipe(5), 8);
        check(deposition.inputs().get(0).count() == 16 && deposition.fluidInputs().get(0).amount() == 8_000
                        && deposition.outputs().stream().allMatch(s -> s.count() == 8)
                        && deposition.fluidOutputs().get(0).amount() == 8_000 && deposition.ticks() == 600,
                "eight parallel depositions consume and deliver eight recipes in one cycle");
        var max = ExoticProcessCatalog.scaled(ExoticProcessCatalog.recipe(1), 16);
        check(max.inputs().get(0).count() == 16 && max.fluidInputs().get(0).amount() == 16_000
                        && max.fluidOutputs().size() == 2 && max.fluidOutputs().stream().allMatch(f -> f.amount() == 16_000),
                "a UV leach fills both output tanks without losing the spent liquor");
        check(ExoticProcessCatalog.scaled(ExoticProcessCatalog.recipe(3), 16).inputs().get(0).count() == 64
                        && ExoticProcessCatalog.scaled(ExoticProcessCatalog.recipe(4), 16).fluidOutputs().get(0).amount() == 15_200,
                "the largest salt charge fits the input slot and retains the five percent loss");
        var water = ExoticProcessCatalog.scaled(ExoticProcessCatalog.recipe(ExoticProcessCatalog.TRIAL), 4);
        check(water.fluidInputs().equals(List.of(new ExoticProcessCatalog.Fluid("Water", 4_000)))
                        && water.outputs().isEmpty() && water.fluidOutputs().isEmpty(),
                "the commissioning batch takes water and cannot produce metal");
    }

    private static void completeRecipe(Rig rig) {
        rig.step();
        check(rig.starts == 1 && rig.state.batch == rig.batch, "one charge is reserved before conditioning");
        check(rig.state.progress == 0 && rig.commits == 0, "cold chambers cannot produce output");
        rig.untilDone();
        check(rig.commits == 1 && rig.starts == 1, "the reserved recipe commits exactly once");
        check(rig.recipe.ticks() == ExoticProcessCatalog.CONTROL_POINTS
                        ? rig.workTicks >= 640 && rig.workTicks <= 801 : rig.workTicks == rig.recipe.ticks(),
                "only eligible ticks advance the recipe");
        check(rig.paidTicks > rig.workTicks, "conditioning has an actual energy cost");
        rig.run(30);
        check(rig.commits == 1, "idling does not repeat a completed batch");
    }

    private static void legacyReservations() {
        for (int batch = 1; batch <= 5; batch++) {
            String chamber = ExoticProcessCatalog.recipe(batch).machine();
            for (String machine : List.of(chamber, ExoticProcessCatalog.LARGE_REACTOR)) {
                Rig rig = new Rig(batch, machine, 1);
                rig.state.batch = batch;
                rig.output = false;
                rig.run(1_500);
                check(rig.state.done && rig.commits == 0 && rig.workTicks == rig.recipe.ticks(),
                        "legacy charges finish at original cost without external control");
                rig.output = true;
                rig.step();
                check(rig.commits == 1 && rig.starts == 0, "a queued legacy output commits once without recharging");
                if (ExoticProcessCatalog.canStart(machine, rig.recipe, 1)) continue;
                rig.step();
                check(rig.status == ExoticProcessEngine.INVALID && rig.state.batch == 0,
                        "a completed legacy charge cannot authorize another old-style run");
            }
        }
    }

    private static void controlBoundaries() {
        check(ExoticProcessEngine.signal(-400) == 1 && ExoticProcessEngine.signal(400) == 15
                        && ExoticProcessEngine.signal(0) == 8 && ExoticProcessEngine.signal(-39) == 8
                        && ExoticProcessEngine.signal(-80) == 6 && ExoticProcessEngine.signal(80) == 10,
                "the comparator uses complete increments and reserves zero for inactive meters");
        check(ExoticProcessEngine.points(-100, 100) == 25 && ExoticProcessEngine.points(101, -100) == 20
                        && ExoticProcessEngine.points(240, -240) == 20 && ExoticProcessEngine.points(-241, 0) == 0
                        && ExoticProcessEngine.points(0, 241) == 0,
                "both process variables must be in the same inclusive control window");
        Rig rig = Rig.hot(42);
        rig.manual = 0;
        rig.run(500);
        check(rig.state.x == 400 && rig.state.y == 400 && rig.status == ExoticProcessEngine.OUTSIDE,
                "a disconnected circuit reaches the upper limits and cannot finish");
        int progress = rig.state.progress;
        rig.run(100);
        check(rig.state.progress == progress && rig.paidTicks == 600 && rig.utilityTicks == 600,
                "out-of-window correction still costs power and utilities");
        rig.manual = 3;
        rig.run(500);
        check(rig.state.x == -400 && rig.state.y == -400 && !rig.state.done,
                "permanent valve commands also miss the window");
        rig.manual = -1;
        rig.untilDone();
        check(rig.starts == 1, "a player can rescue the original charge with feedback");
    }

    private static void controlTiming() {
        Rig rig = Rig.hot(42);
        rig.manual = 0;
        rig.run(120);
        check(rig.state.x == 240 && rig.state.pressure == 2_820_000 && rig.state.progress == 485
                        && rig.status == ExoticProcessEngine.OUTSIDE,
                "after six seconds the reference batch has spent two steps outside");
        rig.manual = -1;
        rig.run(5);
        check(rig.state.commands == 3 && rig.state.cooling == 0 && rig.state.vent == 0,
                "the newly sampled commands wait one step before moving the valves");
        rig.run(5);
        check(rig.state.x == 265 && rig.state.cooling == 1 && rig.state.vent == 1,
                "at 6.5 seconds the valves are a quarter open and the temperature is 213.25");
        rig.run(20);
        check(rig.status == ExoticProcessEngine.WORKING && rig.state.progress == 505,
                "the corrected batch first resumes at 7.5 seconds");
        rig.run(590);
        check(rig.state.done && !rig.state.external() && rig.state.progress == 3_200,
                "the late feedback run finishes at 37 seconds and relinquishes the instruments");
        rig.output = false;
        rig.run(50);
        check(rig.commits == 0 && rig.paidTicks == 740 && rig.status == ExoticProcessEngine.OUTPUT,
                "blocked output cannot rerun the controller or burn more power");
        rig.output = true;
        rig.step();
        check(rig.commits == 1 && rig.state.batch == 0, "the four-portion charge commits exactly once");
    }

    private static void controlRecovery() {
        Rig rig = Rig.hot(42);
        rig.manual = 0;
        rig.run(120);
        rig.manual = -1;
        rig.run(9);
        int rng = rig.state.rng;
        rig.energy = false;
        rig.run(300);
        check(!rig.state.external() && rig.state.temperature == ExoticProcessEngine.AMBIENT_C
                        && rig.state.pressure == ExoticProcessEngine.ATMOSPHERE_PA,
                "loss of power takes the instruments offline while the chamber coasts");
        rig.energy = true;
        rig.utilityFault = ExoticProcessEngine.NO_KU;
        rig.run(20);
        rig.utilityFault = ExoticProcessEngine.NO_HEAT;
        rig.run(20);
        check(rig.paidTicks == 129 && rig.utilityTicks == 129 && rig.state.rng == rng && rig.state.cycle == 49,
                "all three utility failures suspend the same partially elapsed step");
        rig.utilityFault = ExoticProcessEngine.IDLE;
        for (int tick = 0; tick < 400 && !rig.state.external(); tick++) rig.step();
        check(rig.state.external() && rig.state.x == 256 && rig.state.y == 266
                        && rig.state.pressure == 2_832_500 && rig.state.commands == 3
                        && rig.state.progress == 485 && rig.state.rng == rng && rig.state.cycle == 49,
                "restoring power returns to the saved excursion");
        rig.step();
        check(rig.state.cooling == 1 && rig.state.vent == 1 && rig.state.x == 265 && rig.state.y == 268,
                "the pending valve motion resumes after the one remaining tick");
        rig.run(610);
        check(rig.state.done && rig.starts == 1, "restored drift follows the uninterrupted run to completion");
    }

    private static void controlSamples() {
        for (int open : new int[]{10, 9}) {
            int ticks = 0;
            int excursions = 0;
            for (int batch = 1; batch <= 1_000; batch++) {
                Rig rig = Rig.hot(batch);
                rig.open = open;
                boolean outside = false;
                for (int tick = 0; tick < 2_000 && !rig.state.done; tick++) {
                    rig.step();
                    outside |= rig.status == ExoticProcessEngine.OUTSIDE;
                }
                if (!rig.state.done) throw new AssertionError("stalled batch " + batch);
                if (outside) excursions++;
                ticks += rig.paidTicks;
            }
            check(excursions == 0 && ticks == (open == 10 ? 683_880 : 641_875),
                    "the seeded feedback traces match the two independent thousand-batch trials");
        }
    }

    private static void pressureWindow() {
        Rig rig = new Rig(1);
        rig.run(100);
        check(rig.state.temperature == 200 && rig.state.pressure < 2_000_000,
                "a hot digester still waits for pressure");
        check(rig.state.progress == 0 && rig.status == ExoticProcessEngine.PRESSURE,
                "heating alone cannot bypass pressure");
        rig.run(160);
        int progress = rig.state.progress;
        check(progress > 0, "the pressure reaction actually started before the outage");
        rig.energy = false;
        rig.run(200);
        check(rig.state.progress == progress && rig.state.temperature == 20,
                "an unpowered digester cools without losing the charge progress");
        rig.energy = true;
        rig.step();
        check(rig.state.progress == progress, "restored power must recondition the chamber");
        rig.untilDone();
        check(rig.starts == 1, "reconditioning never reserves a second charge");
        ExoticProcessEngine.State state = new ExoticProcessEngine.State();
        state.temperature = 200;
        state.pressure = 3_000_001;
        check(ExoticProcessEngine.gate(ExoticProcessCatalog.DIGESTER, state) == ExoticProcessEngine.PRESSURE,
                "overpressure also stops processing");
        state.pressure = 2_500_000;
        state.temperature = 221;
        check(ExoticProcessEngine.gate(ExoticProcessCatalog.DIGESTER, state) == ExoticProcessEngine.HEATING,
                "the process checks an upper temperature bound");
    }

    private static void saltFreezeAndResume() {
        Rig rig = new Rig(2);
        rig.run(200);
        int progress = rig.state.progress;
        check(progress > 0, "a conditioned dry salt charge advances");
        rig.energy = false;
        rig.run(200);
        check(rig.state.temperature < 455 && rig.state.progress == progress, "salt freezes during a long outage");
        rig.energy = true;
        rig.step();
        check(rig.status == ExoticProcessEngine.FROZEN && rig.state.progress == progress,
                "a frozen charge needs remelting before progress resumes");
        rig.untilDone();
        check(rig.starts == 1 && rig.commits == 1, "a frozen batch is neither lost nor duplicated");
    }

    private static void depositionUtilitiesAndVacuum() {
        Rig rig = new Rig(5);
        rig.argon = false;
        rig.run(10);
        check(rig.paidTicks == 0 && rig.status == ExoticProcessEngine.ARGON, "argon is an actual interlock");
        rig.argon = true;
        rig.coolant = false;
        rig.step();
        check(rig.paidTicks == 0 && rig.status == ExoticProcessEngine.COOLANT,
                "the cold trap needs cooling before the heaters run");
        rig.coolant = true;
        rig.run(260);
        check(rig.state.progress > 0 && rig.state.pressure <= 100, "a dual-zone low-pressure chamber runs");
        int progress = rig.state.progress;
        int paid = rig.paidTicks;
        rig.argon = false;
        rig.run(20);
        check(rig.state.pressure > 100 && rig.state.progress == progress, "loss of purge lets pressure recover");
        check(rig.paidTicks == paid, "missing utilities do not consume main energy");
        rig.argon = true;
        rig.step();
        check(rig.state.progress == progress, "utility restoration still needs vacuum recovery");
        rig.untilDone();
        check(rig.utilityTicks == rig.paidTicks, "every conditioning and processing tick pays its utilities");
        ExoticProcessEngine.State state = new ExoticProcessEngine.State();
        state.temperature = 450;
        state.hot = 1099;
        state.pressure = 25;
        check(ExoticProcessEngine.gate(ExoticProcessCatalog.DEPOSITION, state) == ExoticProcessEngine.HEATING,
                "a cold deposition core cannot process even at correct pressure");
        state.hot = 1200;
        state.temperature = 501;
        check(ExoticProcessEngine.gate(ExoticProcessCatalog.DEPOSITION, state) == ExoticProcessEngine.HEATING,
                "the precursor zone has an independent upper temperature bound");
    }

    private static void persistenceAndBlockedCommit() {
        Rig rig = new Rig(5);
        rig.run(300);
        ExoticProcessEngine.State restored = new ExoticProcessEngine.State();
        restored.batch = rig.state.batch;
        restored.progress = rig.state.progress;
        restored.temperature = rig.state.temperature;
        restored.hot = rig.state.hot;
        restored.pressure = rig.state.pressure;
        restored.done = rig.state.done;
        restored.portions = rig.state.portions;
        rig.state = restored;
        rig.output = false;
        for (int tick = 0; tick < 1_000 && !rig.state.done; tick++) rig.step();
        rig.run(50);
        check(rig.commits == 0 && rig.state.done && rig.status == ExoticProcessEngine.OUTPUT,
                "a finished batch persists while output is blocked");
        int paid = rig.paidTicks;
        rig.run(50);
        check(rig.paidTicks == paid, "a finished batch does not burn utilities while blocked");
        rig.output = true;
        rig.energy = false;
        rig.step();
        check(rig.commits == 1 && rig.state.batch == 0, "restored output commits without reprocessing");
        rig.run(20);
        check(rig.commits == 1 && rig.starts == 1, "restoring state never doubles the reservation or output");
    }

    private static void blockedStart() {
        Rig rig = new Rig(1);
        rig.output = false;
        rig.run(20);
        check(rig.starts == 0 && rig.input && rig.paidTicks == 0,
                "a blocked destination prevents reservation and leaves the inputs intact");
        rig.output = true;
        rig.untilDone();
        check(rig.commits == 1, "clearing a blocked destination starts the waiting charge");
    }

    private static void invalidSavedRecipe() {
        Rig rig = new Rig(1);
        rig.state.batch = 1000;
        rig.run(10);
        check(rig.status == ExoticProcessEngine.INVALID && rig.paidTicks == 0 && rig.commits == 0,
                "an unknown persisted recipe cannot turn into a free output");
        rig.state.batch = 5;
        rig.step();
        check(rig.status == ExoticProcessEngine.INVALID, "a deposition batch cannot run in the digester");
    }

    private static void catalogLedger() {
        HashSet<String> ids = new HashSet<>();
        for (ExoticProcessCatalog.Recipe recipe : ExoticProcessCatalog.RECIPES)
            check(ids.add(recipe.id()), "catalog recipe IDs are unique");
        ExoticProcessCatalog.Recipe deposition = ExoticProcessCatalog.RECIPES.get(4);
        check(deposition.inputs().get(0).prefix().equals("stick") && deposition.inputs().get(0).count() == 2
                        && deposition.outputs().get(1).material().equals("Tungsten")
                        && deposition.outputs().get(1).count() == 1,
                "two half-unit tungsten rods return exactly one unit of tungsten powder");
        ExoticProcessCatalog.Recipe regeneration = ExoticProcessCatalog.RECIPES.get(3);
        check(regeneration.fluidOutputs().get(0).amount() < regeneration.fluidInputs().get(0).amount(),
                "salt regeneration requires makeup instead of duplicating carrier salt");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static final class Rig implements ExoticProcessEngine.Access {
        final int batch;
        final ExoticProcessCatalog.Recipe recipe;
        final String machine;
        final int portions;
        ExoticProcessEngine.State state = new ExoticProcessEngine.State();
        boolean input = true, output = true, energy = true, argon = true, coolant = true;
        int starts, commits, paidTicks, utilityTicks, workTicks, status;
        int seed = 42, open = 10, manual = -1, utilityFault;
        Rig(int batch) { this(batch, ExoticProcessCatalog.minimum(ExoticProcessCatalog.recipe(batch)).type(), 4); }
        Rig(int batch, String machine, int portions) {
            this.batch = batch;
            this.machine = machine;
            this.portions = portions;
            recipe = ExoticProcessCatalog.scaled(ExoticProcessCatalog.recipe(batch), portions);
        }
        static Rig hot(int seed) {
            Rig rig = new Rig(ExoticProcessCatalog.LEACH);
            rig.seed = seed;
            rig.state.temperature = rig.state.hot = 200;
            rig.state.pressure = 2_500_000;
            return rig;
        }
        void step() {
            status = ExoticProcessEngine.tick(machine, state, this);
            if (status == ExoticProcessEngine.WORKING) workTicks++;
        }
        void run(int ticks) { for (int i = 0; i < ticks; i++) step(); }
        void untilDone() {
            for (int i = 0; i < 10_000 && commits == 0; i++) step();
            check(commits == 1, "a supplied process completes within its conditioning budget");
        }
        @Override public int start() {
            if (!input || !output) return 0;
            input = false;
            starts++;
            state.portions = portions;
            state.rng = (int) (seed * 2_654_435_761L);
            return batch;
        }
        @Override public int startStatus() { return output ? ExoticProcessEngine.INPUT : ExoticProcessEngine.OUTPUT; }
        @Override public boolean commit(ExoticProcessCatalog.Recipe recipe) {
            if (!output) return false;
            check(this.recipe.equals(recipe), "commit uses exactly the reserved batch size");
            commits++;
            return true;
        }
        @Override public int utilityStatus(String machine) {
            if (utilityFault != ExoticProcessEngine.IDLE) return utilityFault;
            if (!ExoticProcessCatalog.DIGESTER.equals(machine) && !argon) return ExoticProcessEngine.ARGON;
            if (ExoticProcessCatalog.DEPOSITION.equals(machine) && !coolant) return ExoticProcessEngine.COOLANT;
            return ExoticProcessEngine.IDLE;
        }
        @Override public boolean consumeEnergy(long amount) {
            if (amount != recipe.euPerTick()) throw new AssertionError("incorrect charge power " + amount);
            if (!energy) return false;
            paidTicks++;
            return true;
        }
        @Override public void consumeUtilities(String machine) { utilityTicks++; }
        @Override public int commands() {
            if (manual >= 0) return manual;
            return latch(state.x, 1) | latch(state.y, 2);
        }
        private int latch(int offset, int mask) {
            int value = ExoticProcessEngine.signal(offset);
            return value >= open ? mask : value <= 16 - open ? 0 : state.commands & mask;
        }
    }
}
