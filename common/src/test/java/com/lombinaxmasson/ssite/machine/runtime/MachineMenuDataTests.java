package com.lombinaxmasson.ssite.machine.runtime;

import net.minecraft.world.inventory.SimpleContainerData;

/** Exercise the menu wire layout without a world or a running client. */
final class MachineMenuDataTests {
    private MachineMenuDataTests() {}

    static void run() {
        var fields = new SimpleContainerData(MachineMenuData.valueCount(2));
        fields.set(MachineMenuData.CAPPED_ENERGY, Integer.MAX_VALUE);
        fields.set(MachineMenuData.PROGRESS, 625);
        fields.set(MachineMenuData.TOGGLES, 0x80000001);
        fields.set(MachineMenuData.AMOUNT_START + 1, 65_536);
        fields.set(MachineMenuData.fluidStart(2), -1);
        fields.set(MachineMenuData.fluidStart(2) + 1, 32_768);
        long stored = 0x1234_5678_9ABC_DEF0L;
        var wire = new MachineMenuData(fields);
        roundTrip(wire, 2, stored);
        int[] expected = {
                0xFFFF, 0x7FFF, 625, 0, 1, 0x8000,
                0, 0, 0, 1, 0xFFFF, 0xFFFF, 0x8000, 0,
                0xDEF0, 0, 0x9ABC, 0, 0x5678, 0, 0x1234, 0
        };
        for (int i = 0; i < expected.length; i++)
            if (wire.get(i) != expected[i]) throw new AssertionError("Unexpected machine menu slot " + i);

        var noTanks = new MachineMenuData(new SimpleContainerData(MachineMenuData.valueCount(0)));
        for (long energy : new long[]{0, 32_767, 32_768, 65_535, 1L << 31, Long.MAX_VALUE})
            roundTrip(noTanks, 0, energy);
        System.out.println("MachineMenuDataTests: menu slot layout and signed-short round trips passed.");
    }

    private static void roundTrip(MachineMenuData wire, int tanks, long energy) {
        if (wire.getCount() != 14 + 4 * tanks) throw new AssertionError("Changed machine menu slot count");
        for (int i = 0; i < 4; i++)
            wire.values().set(MachineMenuData.energyStart(tanks) + i, MachineMenuData.word(energy, i));
        var received = new SimpleContainerData(wire.values().getCount());
        var client = new MachineMenuData(received);
        for (int i = wire.getCount() - 1; i >= 0; i--) client.set(i, (short) wire.get(i));
        for (int i = 0; i < received.getCount(); i++)
            if (received.get(i) != wire.values().get(i)) throw new AssertionError("Lost bits in menu field " + i);
        if (MachineMenuData.storedEnergy(received, tanks) != energy) throw new AssertionError("Lost energy bits");
    }
}
