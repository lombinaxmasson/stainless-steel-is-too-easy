package com.lombinaxmasson.ssite.machine.runtime;

import net.minecraft.world.inventory.ContainerData;

/** Logical menu fields carried as pairs of low-first, signed 16-bit slots. */
record MachineMenuData(ContainerData values) implements ContainerData {
    static final int CAPPED_ENERGY = 0;
    static final int PROGRESS = 1;
    static final int TOGGLES = 2;
    static final int AMOUNT_START = 3;
    private static final int WORD_MASK = 0xFFFF;
    private static final int WORDS_PER_INT = Integer.SIZE / Short.SIZE;
    private static final int ENERGY_WORDS = Long.SIZE / Short.SIZE;

    static int fluidStart(int tanks) { return AMOUNT_START + tanks; }
    static int energyStart(int tanks) { return fluidStart(tanks) + tanks; }
    static int valueCount(int tanks) { return energyStart(tanks) + ENERGY_WORDS; }

    static int word(long value, int index) {
        return (int) (value >>> (Short.SIZE * index)) & WORD_MASK;
    }

    // Each energy word occupies a full logical int, including its zero high slot.
    static long storedEnergy(ContainerData values, int tanks) {
        int start = energyStart(tanks);
        long result = 0;
        for (int i = 0; i < ENERGY_WORDS; i++) {
            result |= (long) (values.get(start + i) & WORD_MASK) << (Short.SIZE * i);
        }
        return result;
    }

    @Override public int get(int index) {
        return word(values.get(index / WORDS_PER_INT), index % WORDS_PER_INT);
    }

    @Override public void set(int index, int value) {
        int field = index / WORDS_PER_INT;
        int shift = Short.SIZE * (index % WORDS_PER_INT);
        values.set(field, (values.get(field) & ~(WORD_MASK << shift)) | ((value & WORD_MASK) << shift));
    }

    @Override public int getCount() { return values.getCount() * WORDS_PER_INT; }
}
