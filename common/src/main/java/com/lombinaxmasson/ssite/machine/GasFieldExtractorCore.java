package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehaviorContext;
import com.lombinaxmasson.ssite.worldgen.GasFieldPlan;
import gregtech.api.addon.platform.AddonFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

/** Field selection, shared quota and output for the KU drilling rig. */
public final class GasFieldExtractorCore {

    public static final String MACHINE_TYPE = "gas_field_extractor";
    /** The rig delivers untreated wellhead gas; only U-01 treatment makes it a burnable fuel. */
    public static final String RAW_GAS = "GenGas_RawNaturalGas";

    public static final long KU_PER_TICK = 16, KU_CAPACITY = 6_400;
    public static final int TANK_CAPACITY = 8_000;
    public static final int WELL_RATE = 4;
    public static final int SCAN_RADIUS = 5, SCAN_DEPTH = 6;
    public static final int RESCAN_TICKS = 40;

    public static final int ST_UNFORMED = 0, ST_NO_FIELD = 1, ST_NO_WELLS = 2, ST_WAIT_KU = 3,
            ST_OUTPUT_BLOCKED = 4, ST_QUOTA = 5, ST_WORKING = 6;

    public static final String K_FORMED = "structure.formed", K_STATUS = "extractor.status",
            K_WELLS = "extractor.wells", K_BUDGET = "extractor.budget", K_SCAN_TICK = "extractor.scan_tick";

    private static final ResourceLocation GAS_SPRING = ResourceLocation.tryBuild("gt6ce", "fluid_spring_gas_natural_gas");

    private GasFieldExtractorCore() {}

    private static final int OUT = 0;

    static void tick(MachineBehaviorContext context) {
        boolean formed = context.structure().formed();
        context.state().setInt(K_FORMED, formed ? 1 : 0);
        int status = formed ? extract(context) : ST_UNFORMED;
        context.state().setInt(K_STATUS, status);
        context.panel().working(status == ST_WORKING);
    }

    private static int extract(MachineBehaviorContext context) {
        Level level = context.level();
        GasFieldPlan plan = GasFieldPlan.at(level, context.pos());
        if (plan == null) return ST_NO_FIELD;

        var state = context.state();
        long now = level.getGameTime();
        long scanned = state.getLong(K_SCAN_TICK);
        int wells = state.getInt(K_WELLS);
        if (scanned <= 0 || now < scanned || now - scanned >= RESCAN_TICKS) {
            wells = countWells(level, context.pos());
            state.setInt(K_WELLS, wells);
            state.setLong(K_SCAN_TICK, now);
        }
        if (wells <= 0) return ST_NO_WELLS;
        if (context.energy().mainStored() < KU_PER_TICK) return ST_WAIT_KU;

        var fluids = context.fluids();
        var gas = AddonFluids.still(RAW_GAS, wanted(wells, plan, TANK_CAPACITY));
        if (gas == null || gas.isEmpty()) return ST_NO_FIELD;
        int amount = fluids.fill(OUT, gas, true);
        if (amount == 0) return ST_OUTPUT_BLOCKED;

        GasFieldLedger ledger = GasFieldLedger.forLevel(level);
        boolean granted = ledger.request(now, plan, amount);
        state.setInt(K_BUDGET, ledger.remaining(now, plan));
        if (!granted) return ST_QUOTA;

        context.energy().consumeMain(KU_PER_TICK);
        gas.setAmount(amount);
        fluids.fill(OUT, gas, false);
        int pushed = context.world().pushCompressedGas(Direction.UP, gas);
        if (pushed > 0) fluids.drain(OUT, pushed, false);
        return ST_WORKING;
    }

    public static int countWells(Level level, BlockPos controller) {
        int wells = 0;
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                for (int dy = -SCAN_DEPTH; dy <= -1; dy++) {
                    BlockPos pos = controller.offset(dx, dy, dz);
                    if (!level.isLoaded(pos)) continue;
                    if (GAS_SPRING.equals(BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()))) wells++;
                }
            }
        }
        return wells;
    }

    /** Wells are the only source; the field budget and the output tank both cap the same tick. */
    public static int wanted(int wells, GasFieldPlan plan, int room) {
        if (wells <= 0 || plan == null || room <= 0) return 0;
        long wellsRate = (long) wells * WELL_RATE;
        long capped = Math.min(wellsRate, plan.quotaPerTick());
        return (int) Math.min(capped, room);
    }

}
