package com.lombinaxmasson.ssite.machine;

import java.util.HashSet;

/** Exercises the production chamber engine with deterministic resource and storage boundaries. */
public final class ExoticProcessTests {
    private static int checks;

    public static void main(String[] args) {
        machineDeclarations();
        for (int batch = 1; batch <= ExoticProcessCatalog.RECIPES.size(); batch++) {
            completeRecipe(new Rig(batch));
            completeRecipe(new Rig(batch, ExoticProcessCatalog.LARGE_REACTOR));
        }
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
        check(machines.size() == 4, "the three chambers and the large reactor have machine definitions");
        for (var machine : machines) {
            check(machine.items().size() == 4 && machine.fluids().size() == 6,
                    "the declared storage matches the batch adapter's slot indices");
            if (ExoticProcessCatalog.LARGE_REACTOR.equals(machine.casing().machineType())) {
                check(machine.guiWidth() == LargeProcessReactorPanel.WIDTH
                                && machine.guiHeight() == LargeProcessReactorPanel.HEIGHT,
                        "the large reactor reserves its panel and inventory space");
                check(machine.recipeMaps().equals(ExoticProcessCatalog.MACHINES.stream()
                                .map(ExoticProcessCatalog::map).toList()),
                        "the large reactor exposes all three recipe tables");
            } else {
                check(machine.guiWidth() == 176 && machine.guiHeight() == 166,
                        "the single chamber uses the standard inventory geometry");
                check(ExoticProcessMachines.table(machine.casing().machineType()) != null,
                        "each process browser table passes declaration validation");
            }
        }
    }

    private static void completeRecipe(Rig rig) {
        rig.step();
        check(rig.starts == 1 && rig.state.batch == rig.batch, "one charge is reserved before conditioning");
        check(rig.state.progress == 0 && rig.commits == 0, "cold chambers cannot produce output");
        rig.untilDone();
        check(rig.commits == 1 && rig.starts == 1, "the reserved recipe commits exactly once");
        check(rig.workTicks == rig.recipe.ticks(), "only eligible ticks advance the recipe");
        check(rig.paidTicks > rig.workTicks, "conditioning has an actual energy cost");
        rig.run(30);
        check(rig.commits == 1, "idling does not repeat a completed batch");
    }

    private static void pressureWindow() {
        Rig rig = new Rig(1);
        rig.run(100);
        check(rig.state.temperature == 200 && rig.state.pressure < 2_000_000,
                "a hot digester still waits for pressure");
        check(rig.state.progress == 0 && rig.status == ExoticProcessEngine.PRESSURE,
                "heating alone cannot bypass pressure");
        rig.run(120);
        int progress = rig.state.progress;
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
        rig.state = restored;
        rig.output = false;
        while (!rig.state.done) rig.step();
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
        ExoticProcessEngine.State state = new ExoticProcessEngine.State();
        boolean input = true, output = true, energy = true, argon = true, coolant = true;
        int starts, commits, paidTicks, utilityTicks, workTicks, status;
        Rig(int batch) { this(batch, ExoticProcessCatalog.recipe(batch).machine()); }
        Rig(int batch, String machine) {
            this.batch = batch;
            this.machine = machine;
            recipe = ExoticProcessCatalog.recipe(batch);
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
            return batch;
        }
        @Override public int startStatus() { return output ? ExoticProcessEngine.INPUT : ExoticProcessEngine.OUTPUT; }
        @Override public boolean commit(ExoticProcessCatalog.Recipe recipe) {
            if (!output) return false;
            commits++;
            return true;
        }
        @Override public int utilityStatus(String machine) {
            if (!ExoticProcessCatalog.DIGESTER.equals(machine) && !argon) return ExoticProcessEngine.ARGON;
            if (ExoticProcessCatalog.DEPOSITION.equals(machine) && !coolant) return ExoticProcessEngine.COOLANT;
            return ExoticProcessEngine.IDLE;
        }
        @Override public boolean consumeEnergy(long amount) {
            if (!energy) return false;
            paidTicks++;
            return true;
        }
        @Override public void consumeUtilities(String machine) { utilityTicks++; }
    }
}
