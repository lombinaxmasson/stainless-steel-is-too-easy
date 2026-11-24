package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;

import static com.lombinaxmasson.ssite.machine.runtime.MachineDefinition.SlotRole.INPUT;
import static com.lombinaxmasson.ssite.machine.runtime.MachineDefinition.SlotRole.OUTPUT;

/** Native menu coordinates; slot and tank order are shared with the batch adapter. */
public final class LargeProcessReactorPanel {
    public static final int WIDTH = 240, HEIGHT = 228;
    private static final int TANK = ExoticProcessCore.TANK_CAPACITY;

    private LargeProcessReactorPanel() {}

    static MachineDefinition.Builder layout(MachineDefinition.Builder builder) {
        return builder.guiSize(WIDTH, HEIGHT).gui("ssite:textures/gui/large_process_reactor.png")
                .energyGauge(137, 73).progress(108, 129)
                .item(15, 74, INPUT).item(15, 100, INPUT)
                .item(165, 74, OUTPUT).item(165, 100, OUTPUT)
                .fluid(TANK, 38, 73, INPUT).fluid(TANK, 60, 73, INPUT)
                .fluid(TANK, 182, 73, OUTPUT).fluid(TANK, 204, 73, OUTPUT)
                .fluid(TANK, 94, 73, INPUT).fluid(TANK, 115, 73, INPUT);
    }
}
