package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.worldgen.GasFieldPlan;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** One tick of extraction per level. All rigs in an anchor region share the same quota. */
public final class GasFieldLedger {
    private static final Map<Level, GasFieldLedger> LEVELS = new WeakHashMap<>();

    private final Map<GasFieldPlan, Integer> used = new HashMap<>();
    private long tick;

    static synchronized GasFieldLedger forLevel(Level level) {
        return LEVELS.computeIfAbsent(level, key -> new GasFieldLedger());
    }

    public int remaining(long now, GasFieldPlan plan) {
        if (tick != now) {
            used.clear();
            tick = now;
        }
        return plan.quotaPerTick() - used.getOrDefault(plan, 0);
    }

    public boolean request(long now, GasFieldPlan plan, int amount) {
        if (amount <= 0 || amount > remaining(now, plan)) return false;
        used.merge(plan, amount, Integer::sum);
        return true;
    }
}
