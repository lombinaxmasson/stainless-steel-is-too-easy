package com.lombinaxmasson.ssite.worldgen;

import com.lombinaxmasson.ssite.machine.GasFieldExtractorCore;
import com.lombinaxmasson.ssite.machine.GasFieldLedger;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** Pure checks for the deterministic field layout and the shared per-tick extraction budget. */
public final class GasFieldTests {

    private GasFieldTests() {}

    public static void main(String[] args) {
        deterministicPlan();
        chunksShareOnePlan();
        springsFormContinuousBed();
        planFitsOwnRegion();
        ledgerSharedAcrossExtractors();
        ledgerResetsEachTick();
        ledgerSeparatesFields();
        extractorWantedIsCapped();
        System.out.println("GasFieldTests: all checks passed");
    }

    private static void deterministicPlan() {
        for (long seed : new long[]{0L, 1L, -1L, Long.MIN_VALUE, Long.MAX_VALUE}) {
            GasFieldPlan plan = findPlan(seed);
            check(plan.equals(GasFieldPlan.at(seed, plan.anchorChunkX(), plan.anchorChunkZ())),
                    "same seed and anchor must reproduce the plan");
        }
    }

    private static void chunksShareOnePlan() {
        for (int startX : new int[]{-128, 0}) {
            for (int startZ : new int[]{-128, 0}) {
                GasFieldPlan plan = findPlan(42L, startX, startZ);
                checkChunksShareOnePlan(plan);
                checkPlanFitsOwnRegion(plan);
            }
        }
    }

    private static void checkChunksShareOnePlan(GasFieldPlan plan) {
        Set<Long> slicedSprings = new HashSet<>();
        for (int dx = 0; dx < GasFieldPlan.REGION_CHUNKS; dx++) {
            for (int dz = 0; dz < GasFieldPlan.REGION_CHUNKS; dz++) {
                int chunkX = plan.anchorChunkX() + dx, chunkZ = plan.anchorChunkZ() + dz;
                GasFieldPlan other = GasFieldPlan.at(plan.seed(), chunkX, chunkZ);
                check(plan.equals(other), "every chunk in the field region must share one plan");
                for (int x = chunkX << 4; x < (chunkX + 1) << 4; x++) {
                    for (int z = chunkZ << 4; z < (chunkZ + 1) << 4; z++) {
                        if (other.isSpring(x, -64, z)) {
                            check(slicedSprings.add(columnKey(x, z)), "chunk slices must not duplicate springs");
                        }
                    }
                }
            }
        }
        check(slicedSprings.size() == plan.springCount(), "chunk slices must cover the complete spring bed");
        checkConnected(slicedSprings);
    }

    private static void springsFormContinuousBed() {
        int horizontalSizes = GasFieldPlan.MAX_RADIUS - GasFieldPlan.MIN_RADIUS + 1;
        int verticalSizes = GasFieldPlan.MAX_RADIUS_Y - GasFieldPlan.MIN_RADIUS_Y + 1;
        boolean[][][] covered = new boolean[horizontalSizes][horizontalSizes][verticalSizes];
        int remaining = horizontalSizes * horizontalSizes * verticalSizes;
        for (int regionX = -128; regionX < 128 && remaining > 0; regionX++) {
            for (int regionZ = -128; regionZ < 128 && remaining > 0; regionZ++) {
                GasFieldPlan plan = GasFieldPlan.at(0L, regionX * GasFieldPlan.REGION_CHUNKS,
                        regionZ * GasFieldPlan.REGION_CHUNKS);
                if (plan == null) continue;
                int x = plan.radiusX() - GasFieldPlan.MIN_RADIUS;
                int z = plan.radiusZ() - GasFieldPlan.MIN_RADIUS;
                int y = plan.radiusY() - GasFieldPlan.MIN_RADIUS_Y;
                if (covered[x][z][y]) continue;
                covered[x][z][y] = true;
                remaining--;
                checkSpringBed(plan);
                checkPlanFitsOwnRegion(plan);
            }
        }
        check(remaining == 0, "test fixtures must exercise every supported field size");
    }

    private static void checkSpringBed(GasFieldPlan plan) {
        int counted = 0;
        Set<Long> springs = new HashSet<>();
        boolean crossesChunkX = false, crossesChunkZ = false;
        for (int x = plan.minX() - 1; x <= plan.maxX() + 1; x++) {
            boolean rowStarted = false, rowEnded = false;
            for (int z = plan.minZ() - 1; z <= plan.maxZ() + 1; z++) {
                boolean spring = plan.isSpring(x, -64, z);
                check(spring == plan.covers(x, z), "every column of the footprint must have a bottom spring");
                for (int y = -65; y <= 0; y++) {
                    if (y != -64) check(!plan.isSpring(x, y, z), "springs must only occupy Y=-64");
                }
                check(!plan.contains(x, -65, z), "the field must not extend below the world floor");
                check(!plan.contains(x, plan.maxY() + 1, z), "the cavity must stop at its ceiling");
                if (!spring) {
                    if (rowStarted) rowEnded = true;
                    continue;
                }
                check(!rowEnded, "the spring bed must have no gaps within a row");
                rowStarted = true;
                counted++;
                springs.add(columnKey(x, z));
                check(plan.contains(x, -64, z), "the field must include every spring cell");
                check(plan.contains(x, -63, z), "every spring needs cavity headspace directly above it");
                if ((x & 15) == 15 && plan.isSpring(x + 1, -64, z)) crossesChunkX = true;
                if ((z & 15) == 15 && plan.isSpring(x, -64, z + 1)) crossesChunkZ = true;
            }
        }
        check(counted == plan.springCount(), "spring bed and advertised count must agree");
        check(plan.springCount() >= 1000, "a dense large field must contain at least a thousand spring cells");
        check(crossesChunkX && crossesChunkZ, "the spring bed must remain adjacent across chunk borders");
        checkConnected(springs);
        check(plan.quotaPerTick() >= 1, "field quota must be positive");
        check(plan.quotaPerTick() == Math.max(1, plan.springCount() * GasFieldPlan.FLUID_PER_BLOCK
                / GasFieldPlan.HOST_SPRING_ROLL), "quota must follow the host spring rate");
    }

    private static void checkConnected(Set<Long> springs) {
        Set<Long> remaining = new HashSet<>(springs);
        ArrayDeque<Long> pending = new ArrayDeque<>();
        long first = remaining.iterator().next();
        pending.add(first);
        remaining.remove(first);
        int[][] directions = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!pending.isEmpty()) {
            long column = pending.removeFirst();
            int x = (int) (column >> 32), z = (int) column;
            for (int[] direction : directions) {
                long adjacent = columnKey(x + direction[0], z + direction[1]);
                if (remaining.remove(adjacent)) pending.addLast(adjacent);
            }
        }
        check(remaining.isEmpty(), "all springs must form one face-connected patch");
    }

    private static long columnKey(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }

    private static void planFitsOwnRegion() {
        checkPlanFitsOwnRegion(findPlan(0L));
    }

    private static void checkPlanFitsOwnRegion(GasFieldPlan plan) {
        int anchorX = plan.anchorChunkX() << 4, anchorZ = plan.anchorChunkZ() << 4;
        check(plan.minX() >= anchorX && plan.maxX() < anchorX + GasFieldPlan.REGION_BLOCKS,
                "field must stay inside its region on X");
        check(plan.minZ() >= anchorZ && plan.maxZ() < anchorZ + GasFieldPlan.REGION_BLOCKS,
                "field must stay inside its region on Z");
        check(plan.minY() == -64 && plan.maxY() < 0, "field must start at the bottom bedrock layer");
        check(plan.centerY() == -63, "the widest cavity slice must sit immediately above the spring bed");
        check(plan.ownsChunk(plan.anchorChunkX(), plan.anchorChunkZ())
                && !plan.ownsChunk(plan.anchorChunkX() + GasFieldPlan.REGION_CHUNKS, plan.anchorChunkZ()),
                "field ownership must stop at the region edge");
    }

    private static void ledgerSharedAcrossExtractors() {
        GasFieldLedger ledger = new GasFieldLedger();
        GasFieldPlan plan = findPlan(0L);
        int quota = plan.quotaPerTick();
        int first = Math.max(1, quota / 2);
        check(ledger.request(100L, plan, first), "first extractor fits");
        check(!ledger.request(100L, plan, quota - first + 1),
                "second extractor must not exceed the shared field cap");
        check(ledger.request(100L, plan, quota - first),
                "remaining quota is shared, not duplicated");
        check(ledger.remaining(100L, plan) == 0,
                "both extractors draw from one ledger");
    }

    private static void ledgerResetsEachTick() {
        GasFieldLedger ledger = new GasFieldLedger();
        GasFieldPlan plan = findPlan(0L);
        check(ledger.request(100L, plan, plan.quotaPerTick()),
                "full quota fits in one tick");
        check(new GasFieldLedger().remaining(100L, plan) == plan.quotaPerTick(),
                "another world with the same seed and tick has its own budget");
        check(ledger.remaining(101L, plan) == plan.quotaPerTick(),
                "next tick starts with a fresh budget");
        check(ledger.request(101L, plan, plan.quotaPerTick()),
                "the same budget is available again next tick");
        check(ledger.remaining(100L, plan) == plan.quotaPerTick(), "a clock rollback discards stale usage");
    }

    private static void ledgerSeparatesFields() {
        GasFieldLedger ledger = new GasFieldLedger();
        GasFieldPlan first = findPlan(0L);
        GasFieldPlan second = null;
        for (int step = GasFieldPlan.REGION_CHUNKS; second == null && step < 400; step += GasFieldPlan.REGION_CHUNKS) {
            second = GasFieldPlan.at(1L, first.anchorChunkX() + step, first.anchorChunkZ());
        }
        check(second != null && !first.equals(second), "expected a second, different field");
        check(ledger.request(200L, first, first.quotaPerTick()),
                "first field is full");
        check(ledger.request(200L, second, second.quotaPerTick()),
                "second field keeps its own budget");
    }

    private static void extractorWantedIsCapped() {
        GasFieldPlan plan = findPlan(0L);
        check(GasFieldExtractorCore.wanted(1, plan) == GasFieldExtractorCore.WELL_RATE,
                "a single well offers only its own production");
        int wells = plan.quotaPerTick() / GasFieldExtractorCore.WELL_RATE + 1;
        int offer = GasFieldExtractorCore.wanted(wells, plan);
        check(offer == plan.quotaPerTick(), "many wells can offer the full field quota in one tick");
        GasFieldLedger ledger = new GasFieldLedger();
        check(ledger.request(100L, plan, offer), "the capped offer fits a fresh field budget");
        check(!ledger.request(100L, plan, GasFieldExtractorCore.wanted(1, plan)),
                "a second extractor cannot exceed the shared budget in the same tick");
    }

    private static GasFieldPlan findPlan(long seed) {
        return findPlan(seed, 0, 0);
    }

    private static GasFieldPlan findPlan(long seed, int startChunkX, int startChunkZ) {
        for (int x = 0; x < 256; x++) {
            for (int z = 0; z < 256; z++) {
                GasFieldPlan plan = GasFieldPlan.at(seed, startChunkX + x * GasFieldPlan.REGION_CHUNKS,
                        startChunkZ + z * GasFieldPlan.REGION_CHUNKS);
                if (plan != null) return plan;
            }
        }
        throw new AssertionError("no gas field found in the search window");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
