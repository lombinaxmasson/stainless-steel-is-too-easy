package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.platform.AddonFluids;
import gregtech.api.addon.platform.AddonItems;
import gregtech.api.addon.platform.BehaviorState;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.energy.EnergyType;
import gregtech.engine.stack.StackCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Server-side storage adapter for sealed, electrically conditioned process chambers. */
public final class ExoticProcessCore {
    public static final int INPUT_0 = 0, INPUT_1 = 1, OUTPUT_0 = 2, OUTPUT_1 = 3;
    public static final int FLUID_INPUT_0 = 0, FLUID_INPUT_1 = 1, FLUID_OUTPUT_0 = 2,
            FLUID_OUTPUT_1 = 3, ARGON_TANK = 4, COOLANT_TANK = 5;
    public static final int TANK_CAPACITY = 16_000;
    public static final long EU_CAPACITY = 2_000_000;
    public static final String K_STATUS = "exotic.status", K_TEMPERATURE = "exotic.temperature_c",
            K_HOT = "exotic.hot_c", K_PRESSURE = "exotic.pressure_pa", K_PROGRESS = "exotic.progress",
            K_RECIPE = "exotic.recipe", K_DONE = "exotic.done", K_FORMAT = "exotic.format",
            K_DURATION = "exotic.duration", K_FORMED = "structure.formed";
    public static final String K_SELECTED = "exotic.selected", K_PORTIONS = "exotic.portions",
            K_EXTERNAL = "exotic.external", K_X = "exotic.temp_offset", K_Y = "exotic.pressure_offset",
            K_DX = "exotic.temp_step", K_DY = "exotic.pressure_step", K_COOLING = "exotic.cooling",
            K_VENT = "exotic.vent", K_COMMANDS = "exotic.commands", K_LOWEST = "exotic.lowest",
            K_MISSING = "exotic.missing";
    private static final String K_RANDOM = "exotic.random", K_CYCLE = "exotic.cycle",
            K_HEAT_DRIFT = "exotic.heat_drift", K_GAS_DRIFT = "exotic.gas_drift";
    public static final int ASSEMBLY = 16, BATCH_LIMIT = 17;

    private ExoticProcessCore() {}

    public static boolean matches(ItemStack stack, ExoticProcessCatalog.Solid solid) {
        ItemStack expected = AddonItems.stack(solid.prefix(), solid.material(), solid.count());
        return stack != null && !stack.isEmpty() && !expected.isEmpty()
                && StackCompat.sameItem(stack, expected);
    }

    public static boolean canInsert(String machine, int slot, ItemStack stack) {
        if (slot < INPUT_0 || slot > INPUT_1) return false;
        return ExoticProcessCatalog.RECIPES.stream().filter(r -> acceptsFeed(machine, r))
                .anyMatch(r -> slot < r.inputs().size() && matches(stack, r.inputs().get(slot)));
    }

    static boolean acceptsFeed(String machine, ExoticProcessCatalog.Recipe recipe) {
        return ExoticProcessCatalog.canStart(machine, recipe, ReactorTier.of(machine) == null ? 1 : 4);
    }

    public static boolean select(String machine, BehaviorState state, int portions) {
        if (ReactorTier.of(machine) == null || state.getLong(K_RECIPE) != 0
                || ExoticProcessCatalog.RECIPES.stream().noneMatch(r ->
                        ExoticProcessCatalog.canStart(machine, r, portions))) return false;
        state.setLong(K_SELECTED, portions);
        return true;
    }

    static boolean legacy(BehaviorState state) {
        return state.getLong(K_RECIPE) > 0 && state.getLong(K_RECIPE) < ExoticProcessCatalog.TRIAL
                && state.getLong(K_PORTIONS) <= 1;
    }

    public static void initialize(BehaviorState state) {
        if (state.getLong(K_FORMAT) != 0) return;
        state.setLong(K_FORMAT, 2);
        state.setLong(K_TEMPERATURE, ExoticProcessEngine.AMBIENT_C);
        state.setLong(K_HOT, ExoticProcessEngine.AMBIENT_C);
        state.setLong(K_PRESSURE, ExoticProcessEngine.ATMOSPHERE_PA);
    }

    public static void tick(String machine, MachineBehaviorContext context) {
        BehaviorState storage = context.state();
        initialize(storage);
        ReactorTier tier = ReactorTier.of(machine);
        if (storage.getLong(K_FORMAT) == 1) {
            // A pre-tier reservation owns one original charge, including a blocked final commit.
            if (storage.getLong(K_RECIPE) != 0) storage.setLong(K_PORTIONS, 1);
            else if (tier != null) context.energy().consumeMain(context.energy().mainStored());
            storage.setLong(K_FORMAT, 2);
        }
        if (tier != null) {
            if (storage.getLong(K_SELECTED) == 0) storage.setLong(K_SELECTED, 4);
            boolean formed = context.structure().formed();
            boolean justBroken = storage.getBoolean(K_FORMED) && !formed;
            storage.setBoolean(K_FORMED, formed);
            if (!formed) {
                if (justBroken || storage.getLong(K_LOWEST) == 0 || context.level().getGameTime() % 20 == 0) {
                    var diagnosis = LargeProcessReactorStructure.diagnose(context, tier);
                    storage.setLong(K_LOWEST, diagnosis.lowest());
                    storage.setString(K_MISSING, diagnosis.missing());
                }
                storage.setBoolean(K_EXTERNAL, false);
                storage.setLong(K_STATUS, ExoticProcessEngine.UNFORMED);
                storage.setLong(K_TEMPERATURE, ExoticProcessEngine.AMBIENT_C);
                storage.setLong(K_HOT, ExoticProcessEngine.AMBIENT_C);
                storage.setLong(K_PRESSURE, ExoticProcessEngine.ATMOSPHERE_PA);
                context.panel().working(false);
                return;
            }
            storage.setLong(K_LOWEST, tier.tier());
            storage.setString(K_MISSING, "");
        }
        ExoticProcessEngine.State state = new ExoticProcessEngine.State();
        state.batch = (int) storage.getLong(K_RECIPE);
        if (state.batch != 0) state.portions = (int) storage.getLong(K_PORTIONS);
        state.progress = (int) Math.max(0, Math.min(Integer.MAX_VALUE, storage.getLong(K_PROGRESS)));
        state.temperature = (int) Math.max(20, Math.min(5000, storage.getLong(K_TEMPERATURE)));
        state.hot = (int) Math.max(20, Math.min(5000, storage.getLong(K_HOT)));
        state.pressure = (int) Math.max(0, Math.min(10_000_000, storage.getLong(K_PRESSURE)));
        state.done = storage.getBoolean(K_DONE);
        if (state.controlled()) readControl(storage, state);
        boolean legacy = tier != null && legacy(storage);
        int status = ExoticProcessEngine.tick(machine, state, new ContextAccess(machine, context, state));
        if (legacy && status == ExoticProcessEngine.DONE) context.energy().consumeMain(context.energy().mainStored());
        storage.setLong(K_PORTIONS, state.batch == 0 ? 0 : state.portions);
        if (tier != null) {
            storage.setBoolean(K_EXTERNAL, state.external() &&
                    (status == ExoticProcessEngine.WORKING || status == ExoticProcessEngine.OUTSIDE));
            if (state.controlled() || status == ExoticProcessEngine.DONE) writeControl(storage, state);
        }
        storage.setLong(K_RECIPE, state.batch);
        storage.setLong(K_PROGRESS, state.progress);
        storage.setLong(K_TEMPERATURE, state.temperature);
        storage.setLong(K_HOT, state.hot);
        storage.setLong(K_PRESSURE, state.pressure);
        storage.setBoolean(K_DONE, state.done);
        storage.setLong(K_STATUS, status);
        ExoticProcessCatalog.Recipe recipe = ExoticProcessCatalog.recipe(state.batch);
        int duration = recipe == null ? 0 : state.controlled() ? ExoticProcessCatalog.CONTROL_POINTS : recipe.ticks();
        storage.setLong(K_DURATION, duration);
        context.panel().setProgress(duration == 0 ? 0 : Math.min(1F, state.progress / (float) duration));
        context.panel().working(status == ExoticProcessEngine.WORKING || status == ExoticProcessEngine.OUTSIDE);
    }

    private static void readControl(BehaviorState storage, ExoticProcessEngine.State state) {
        state.x = (int) storage.getLong(K_X);
        state.y = (int) storage.getLong(K_Y);
        state.dx = (int) storage.getLong(K_DX);
        state.dy = (int) storage.getLong(K_DY);
        state.cooling = (int) storage.getLong(K_COOLING);
        state.vent = (int) storage.getLong(K_VENT);
        state.commands = (int) storage.getLong(K_COMMANDS);
        state.rng = storage.getInt(K_RANDOM);
        state.cycle = storage.getInt(K_CYCLE);
        state.heatDrift = storage.getInt(K_HEAT_DRIFT);
        state.gasDrift = storage.getInt(K_GAS_DRIFT);
    }

    private static void writeControl(BehaviorState storage, ExoticProcessEngine.State state) {
        storage.setLong(K_X, state.x);
        storage.setLong(K_Y, state.y);
        storage.setLong(K_DX, state.dx);
        storage.setLong(K_DY, state.dy);
        storage.setLong(K_COOLING, state.cooling);
        storage.setLong(K_VENT, state.vent);
        storage.setLong(K_COMMANDS, state.commands);
        storage.setInt(K_RANDOM, state.rng);
        storage.setInt(K_CYCLE, state.cycle);
        storage.setInt(K_HEAT_DRIFT, state.heatDrift);
        storage.setInt(K_GAS_DRIFT, state.gasDrift);
    }

    /** Normal use opens the inventory; sneak-use reports actual chamber conditions. */
    public static boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) return false;
        if (!context.level().isClientSide) {
            BehaviorState state = context.state();
            initialize(state);
            boolean control = state.getLong(K_DURATION) == ExoticProcessCatalog.CONTROL_POINTS;
            player.displayClientMessage(Component.translatable(control ? "ssite.exotic.control_report" : "ssite.exotic.report",
                    Component.translatable("ssite.exotic.status." + state.getLong(K_STATUS)),
                    state.getBoolean(K_EXTERNAL) ? String.format(java.util.Locale.ROOT, "%.2f", 200 + state.getLong(K_X) * 0.05)
                            : Long.toString(state.getLong(K_TEMPERATURE)), state.getLong(K_HOT), state.getLong(K_PRESSURE),
                    state.getLong(K_PROGRESS)), true);
        }
        return true;
    }

    private static final class ContextAccess implements ExoticProcessEngine.Access {
        private final String machine;
        private final MachineBehaviorContext context;
        private final boolean large;
        private final ExoticProcessEngine.State state;
        private ReactorDrive drive;
        private long heat, kinetic;
        private int startStatus = ExoticProcessEngine.INPUT;

        ContextAccess(String machine, MachineBehaviorContext context, ExoticProcessEngine.State state) {
            this.machine = machine;
            this.context = context;
            this.state = state;
            large = ReactorTier.of(machine) != null;
            if (!large && !ExoticProcessCatalog.SALT.equals(machine)) startStatus = ASSEMBLY;
        }

        @Override public int startStatus() { return startStatus; }
        @Override public int commands() { return ReactorInstruments.commands(context); }

        @Override public int start() {
            int portions = large ? (int) context.state().getLong(K_SELECTED) : 1;
            for (int index = 0; index < ExoticProcessCatalog.RECIPES.size(); index++) {
                var base = ExoticProcessCatalog.RECIPES.get(index);
                if (!ExoticProcessCatalog.canStart(machine, base, portions)) {
                    if (large && acceptsFeed(machine, base) && inputsMatch(base)) startStatus = BATCH_LIMIT;
                    continue;
                }
                var recipe = ExoticProcessCatalog.scaled(base, portions);
                if (!inputsMatch(recipe)) continue;
                if (large && context.energy().mainStored() < recipe.euPerTick()) {
                    startStatus = ExoticProcessEngine.NO_ENERGY;
                    return 0;
                }
                if (!outputRoom(recipe)) {
                    startStatus = ExoticProcessEngine.OUTPUT;
                    return 0;
                }
                for (int slot = 0; slot < recipe.inputs().size(); slot++) {
                    ItemStack remaining = context.inventory().snapshot(slot).copy();
                    remaining.shrink(recipe.inputs().get(slot).count());
                    context.inventory().set(slot, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
                }
                for (int tank = 0; tank < recipe.fluidInputs().size(); tank++) {
                    int amount = recipe.fluidInputs().get(tank).amount();
                    if (context.fluids().drain(tank, amount, false).getAmount() != amount)
                        throw new IllegalStateException("Controlled process lost its reserved fluid input");
                }
                state.portions = portions;
                if (large && ExoticProcessCatalog.DIGESTER.equals(recipe.machine()))
                    state.rng = context.level().random.nextInt();
                return index + 1;
            }
            return 0;
        }

        private boolean inputsMatch(ExoticProcessCatalog.Recipe recipe) {
            for (int slot = 0; slot < recipe.inputs().size(); slot++) {
                ExoticProcessCatalog.Solid input = recipe.inputs().get(slot);
                ItemStack stack = context.inventory().snapshot(slot);
                if (!matches(stack, input) || stack.getCount() < input.count()) return false;
            }
            for (int tank = 0; tank < recipe.fluidInputs().size(); tank++) {
                ExoticProcessCatalog.Fluid input = recipe.fluidInputs().get(tank);
                if (MachineFluids.amount(context.fluids(), tank, input.name()) < input.amount()) return false;
            }
            return true;
        }

        private boolean outputRoom(ExoticProcessCatalog.Recipe recipe) {
            for (int slot = 0; slot < recipe.outputs().size(); slot++) {
                ExoticProcessCatalog.Solid output = recipe.outputs().get(slot);
                ItemStack expected = AddonItems.stack(output.prefix(), output.material(), output.count());
                if (expected.isEmpty() || expected.getCount() > expected.getMaxStackSize()) return false;
                ItemStack existing = context.inventory().snapshot(OUTPUT_0 + slot);
                if (!existing.isEmpty() && (!StackCompat.sameItem(existing, expected)
                        || existing.getCount() + expected.getCount() > existing.getMaxStackSize())) return false;
            }
            for (int tank = 0; tank < recipe.fluidOutputs().size(); tank++) {
                ExoticProcessCatalog.Fluid output = recipe.fluidOutputs().get(tank);
                if (context.fluids().fill(FLUID_OUTPUT_0 + tank,
                        AddonFluids.still(output.name(), output.amount()), true) != output.amount()) return false;
            }
            return true;
        }

        @Override public boolean commit(ExoticProcessCatalog.Recipe recipe) {
            if (!outputRoom(recipe)) return false;
            // Internal tank operations are synchronous; preflight every destination before writing any.
            for (int tank = 0; tank < recipe.fluidOutputs().size(); tank++) {
                ExoticProcessCatalog.Fluid output = recipe.fluidOutputs().get(tank);
                if (context.fluids().fill(FLUID_OUTPUT_0 + tank,
                        AddonFluids.still(output.name(), output.amount()), false) != output.amount())
                    throw new IllegalStateException("Controlled process output changed after preflight");
            }
            for (int slot = 0; slot < recipe.outputs().size(); slot++) {
                ExoticProcessCatalog.Solid output = recipe.outputs().get(slot);
                ItemStack existing = context.inventory().snapshot(OUTPUT_0 + slot).copy();
                if (existing.isEmpty()) existing = AddonItems.stack(output.prefix(), output.material(), output.count());
                else existing.grow(output.count());
                context.inventory().set(OUTPUT_0 + slot, existing);
            }
            return true;
        }

        @Override public int utilityStatus(String machine) {
            if (large) {
                var base = ExoticProcessCatalog.recipe(state.batch);
                heat = ExoticProcessCatalog.heat(base, state.portions);
                kinetic = ExoticProcessCatalog.kinetic(base, state.portions);
                if (context.energy().auxiliaryStored(EnergyType.HU) < heat)
                    return ExoticProcessEngine.NO_HEAT;
                if (kinetic > 0) {
                    BlockPos pos = LargeAodStructure.world(context.pos(), context.facing(), -1, 0, 1);
                    if (!context.level().hasChunkAt(pos)
                            || !(context.level().getBlockEntity(pos) instanceof ReactorDrive socket)
                            || !socket.ssite$consumeDrive(context.pos(), kinetic, false)) return ExoticProcessEngine.NO_KU;
                    drive = socket;
                }
            }
            if (!ExoticProcessCatalog.DIGESTER.equals(machine)
                    && MachineFluids.amount(context.fluids(), ARGON_TANK, "GenGas_Argon") < state.portions)
                return ExoticProcessEngine.ARGON;
            if (ExoticProcessCatalog.DEPOSITION.equals(machine)
                    && MachineFluids.amount(context.fluids(), COOLANT_TANK, "DistW") < 2 * state.portions)
                return ExoticProcessEngine.COOLANT;
            return ExoticProcessEngine.IDLE;
        }

        @Override public boolean consumeEnergy(long amount) { return context.energy().consumeMain(amount); }
        @Override public void consumeUtilities(String machine) {
            if (large && !context.energy().consumeAuxiliary(EnergyType.HU, heat))
                throw new IllegalStateException("Process heat changed after preflight");
            if (kinetic > 0 && !drive.ssite$consumeDrive(context.pos(), kinetic, true))
                throw new IllegalStateException("Process drive changed after preflight");
            if (!ExoticProcessCatalog.DIGESTER.equals(machine)) context.fluids().drain(ARGON_TANK, state.portions, false);
            if (ExoticProcessCatalog.DEPOSITION.equals(machine)) context.fluids().drain(COOLANT_TANK, 2 * state.portions, false);
        }
    }
}
