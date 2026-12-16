package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;

import static com.lombinaxmasson.ssite.machine.runtime.MachineDefinition.SlotRole.INPUT;
import static com.lombinaxmasson.ssite.machine.runtime.MachineDefinition.SlotRole.OUTPUT;

/** Native menu coordinates; slot and tank order are shared with the batch adapter. */
public final class LargeProcessReactorPanel {
    public static final int WING = 70, WIDTH = 176 + 2 * WING, HEIGHT = 210;
    public static final int BAR_X = WING + 7, BAR_Y = 90, BAR_WIDTH = 162, BAR_HEIGHT = 14;
    public static final int KEYS_Y = 107, BATCH_X = WING + 90, BATCH_WIDTH = BAR_X + BAR_WIDTH - BATCH_X;
    public static final int EU_X = WING + 121, ARGON_X = EU_X + 18, WATER_X = ARGON_X + 18;
    private static final int TANK = ExoticProcessCore.TANK_CAPACITY;

    private LargeProcessReactorPanel() {}

    static MachineDefinition.Builder layout(MachineDefinition.Builder builder) {
        return builder.guiSize(WIDTH, HEIGHT).gui("ssite:textures/gui/large_process_reactor.png")
                .energyGauge(EU_X - 5, 33).progress(BAR_X, BAR_Y)
                .item(6, 51, INPUT).item(6, 69, INPUT)
                .item(293, 51, OUTPUT).item(293, 69, OUTPUT)
                .fluid(TANK, 26, 41, INPUT).fluid(TANK, 46, 41, INPUT)
                .fluid(TANK, 250, 41, OUTPUT).fluid(TANK, 270, 41, OUTPUT)
                .fluid(TANK, ARGON_X - 9, 33, INPUT).fluid(TANK, WATER_X - 9, 33, INPUT);
    }
}
