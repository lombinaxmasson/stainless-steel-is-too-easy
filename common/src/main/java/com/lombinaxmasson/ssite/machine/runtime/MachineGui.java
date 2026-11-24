/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

/**
 * Rendering geometry of the machine GUI: widget sizes and texture atlas
 * coordinates. The fixed sizes also bound the widget placement that
 * {@link MachineDefinition} accepts at declaration time; keep both
 * sides in sync.
 */
public final class MachineGui {
    public static final int SLOT = 18;
    public static final int TANK_WIDTH = 18;
    public static final int TANK_HEIGHT = 54;
    public static final int ENERGY_WIDTH = 10;
    public static final int ENERGY_HEIGHT = 54;
    public static final int PROGRESS_WIDTH = 24;
    public static final int PROGRESS_HEIGHT = 17;
    /** Player inventory starts this far above the bottom of the gui height. */
    public static final int PLAYER_INVENTORY_GAP = 82;
    public static final int UV_SLOT_U = 176;
    public static final int UV_SLOT_V = 0;
    public static final int UV_ENERGY_U = 194;
    public static final int UV_ENERGY_V = 0;
    public static final int UV_ENERGY_FULL_U = 204;
    public static final int UV_TANK_U = 214;
    public static final int UV_TANK_V = 0;
    public static final int UV_TANK_MARKS_U = 232;
    public static final int UV_ARROW_U = 176;
    public static final int UV_ARROW_V = 54;
    public static final int UV_ARROW_FULL_V = 71;
    public static final int UV_TOGGLE_OFF_U = 176;
    public static final int UV_TOGGLE_ON_U = 194;
    public static final int UV_TOGGLE_V = 88;

    private MachineGui() {}
}
