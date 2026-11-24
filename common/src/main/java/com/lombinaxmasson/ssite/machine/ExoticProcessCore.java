package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.platform.AddonFluids;
import gregtech.api.addon.platform.AddonItems;
import gregtech.api.addon.platform.BehaviorState;
import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import gregtech.api.energy.EnergyType;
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

    private ExoticProcessCore() {}

    public static boolean matches(ItemStack stack, ExoticProcessCatalog.Solid solid) {
        ItemStack expected = AddonItems.stack(solid.prefix(), solid.material(), solid.count());
        return stack != null && !stack.isEmpty() && !expected.isEmpty()
                && ExoticProcessBehavior.sameStack(stack, expected);
    }

    public static boolean canInsert(String machine, int slot, ItemStack stack) {
        if (slot < INPUT_0 || slot > INPUT_1) return false;
        return ExoticProcessCatalog.RECIPES.stream().filter(r -> ExoticProcessCatalog.supports(machine, r))
                .anyMatch(r -> slot < r.inputs().size() && matches(stack, r.inputs().get(slot)));
    }

    public static void initialize(BehaviorState state) {
        if (state.getLong(K_FORMAT) != 0) return;
        state.setLong(K_FORMAT, 1);
        state.setLong(K_TEMPERATURE, ExoticProcessEngine.AMBIENT_C);
        state.setLong(K_HOT, ExoticProcessEngine.AMBIENT_C);
        state.setLong(K_PRESSURE, ExoticProcessEngine.ATMOSPHERE_PA);
    }

    public static void tick(String machine, MachineBehaviorContext context) {
        BehaviorState storage = context.state();
        initialize(storage);
        boolean large = LargeProcessReactorStructure.MACHINE_TYPE.equals(machine);
        if (large) {
            boolean formed = context.structure().formed();
            storage.setBoolean(K_FORMED, formed);
            if (!formed) {
                storage.setLong(K_STATUS, ExoticProcessEngine.UNFORMED);
                storage.setLong(K_TEMPERATURE, ExoticProcessEngine.AMBIENT_C);
                storage.setLong(K_HOT, ExoticProcessEngine.AMBIENT_C);
                storage.setLong(K_PRESSURE, ExoticProcessEngine.ATMOSPHERE_PA);
                context.panel().working(false);
                return;
            }
        }
        ExoticProcessEngine.State state = new ExoticProcessEngine.State();
        state.batch = (int) storage.getLong(K_RECIPE);
        state.progress = (int) Math.max(0, Math.min(Integer.MAX_VALUE, storage.getLong(K_PROGRESS)));
        state.temperature = (int) Math.max(20, Math.min(5000, storage.getLong(K_TEMPERATURE)));
        state.hot = (int) Math.max(20, Math.min(5000, storage.getLong(K_HOT)));
        state.pressure = (int) Math.max(0, Math.min(10_000_000, storage.getLong(K_PRESSURE)));
        state.done = storage.getBoolean(K_DONE);
        int status = ExoticProcessEngine.tick(machine, state, new ContextAccess(machine, context));
        storage.setLong(K_RECIPE, state.batch);
        storage.setLong(K_PROGRESS, state.progress);
        storage.setLong(K_TEMPERATURE, state.temperature);
        storage.setLong(K_HOT, state.hot);
        storage.setLong(K_PRESSURE, state.pressure);
        storage.setBoolean(K_DONE, state.done);
        storage.setLong(K_STATUS, status);
        ExoticProcessCatalog.Recipe recipe = ExoticProcessCatalog.recipe(state.batch);
        int duration = recipe == null ? 0 : recipe.ticks();
        storage.setLong(K_DURATION, duration);
        context.panel().setProgress(duration == 0 ? 0 : Math.min(1F, state.progress / (float) duration));
        context.panel().working(status == ExoticProcessEngine.WORKING);
    }

    /** Normal use opens the inventory; sneak-use reports actual chamber conditions. */
    public static boolean onUse(MachineBehaviorContext context, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown() || !player.getItemInHand(hand).isEmpty()) return false;
        if (!context.level().isClientSide) {
            BehaviorState state = context.state();
            initialize(state);
            player.displayClientMessage(Component.translatable("ssite.exotic.report",
                    Component.translatable("ssite.exotic.status." + state.getLong(K_STATUS)),
                    state.getLong(K_TEMPERATURE), state.getLong(K_HOT), state.getLong(K_PRESSURE),
                    state.getLong(K_PROGRESS)), true);
        }
        return true;
    }

    private static final class ContextAccess implements ExoticProcessEngine.Access {
        private final String machine;
        private final MachineBehaviorContext context;
        private final boolean large;
        private int startStatus = ExoticProcessEngine.INPUT;

        ContextAccess(String machine, MachineBehaviorContext context) {
            this.machine = machine;
            this.context = context;
            large = LargeProcessReactorStructure.MACHINE_TYPE.equals(machine);
        }

        @Override public int startStatus() { return startStatus; }

        @Override public int start() {
            for (int index = 0; index < ExoticProcessCatalog.RECIPES.size(); index++) {
                ExoticProcessCatalog.Recipe recipe = ExoticProcessCatalog.RECIPES.get(index);
                if (!ExoticProcessCatalog.supports(machine, recipe) || !inputsMatch(recipe)) continue;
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
                if (!ExoticProcessBehavior.sameFluid(context.fluids().snapshot(tank), input.name())
                        || context.fluids().snapshot(tank).getAmount() < input.amount()) return false;
            }
            return true;
        }

        private boolean outputRoom(ExoticProcessCatalog.Recipe recipe) {
            for (int slot = 0; slot < recipe.outputs().size(); slot++) {
                ExoticProcessCatalog.Solid output = recipe.outputs().get(slot);
                ItemStack expected = AddonItems.stack(output.prefix(), output.material(), output.count());
                if (expected.isEmpty()) return false;
                ItemStack existing = context.inventory().snapshot(OUTPUT_0 + slot);
                if (!existing.isEmpty() && (!ExoticProcessBehavior.sameStack(existing, expected)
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
                if (context.energy().auxiliaryStored(EnergyType.HU) < LargeProcessReactorStructure.HEAT_PER_TICK)
                    return ExoticProcessEngine.NO_HEAT;
                if (ExoticProcessCatalog.DIGESTER.equals(machine) && context.structure().energyParts().stream()
                        .noneMatch(part -> part.name().equals(LargeProcessReactorStructure.KU_IN) && part.satisfied()))
                    return ExoticProcessEngine.NO_KU;
            }
            if (!ExoticProcessCatalog.DIGESTER.equals(machine)
                    && (!ExoticProcessBehavior.sameFluid(context.fluids().snapshot(ARGON_TANK), "GenGas_Argon")
                    || context.fluids().snapshot(ARGON_TANK).getAmount() < 1)) return ExoticProcessEngine.ARGON;
            if (ExoticProcessCatalog.DEPOSITION.equals(machine)
                    && (!ExoticProcessBehavior.sameFluid(context.fluids().snapshot(COOLANT_TANK), "DistW")
                    || context.fluids().snapshot(COOLANT_TANK).getAmount() < 2)) return ExoticProcessEngine.COOLANT;
            return ExoticProcessEngine.IDLE;
        }

        @Override public boolean consumeEnergy(long amount) { return context.energy().consumeMain(amount); }
        @Override public void consumeUtilities(String machine) {
            if (large) context.energy().consumeAuxiliary(EnergyType.HU, LargeProcessReactorStructure.HEAT_PER_TICK);
            if (!ExoticProcessCatalog.DIGESTER.equals(machine)) context.fluids().drain(ARGON_TANK, 1, false);
            if (ExoticProcessCatalog.DEPOSITION.equals(machine)) context.fluids().drain(COOLANT_TANK, 2, false);
        }
    }
}
