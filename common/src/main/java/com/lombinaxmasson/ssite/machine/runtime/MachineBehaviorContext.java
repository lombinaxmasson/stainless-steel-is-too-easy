/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition cf23824fb676cc66f280537de606e03157b9619d (MachineBehaviorContext.java).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.api.addon.platform.BehaviorState;
import gregtech.api.addon.platform.FluidAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

/**
 * The placed machine a behavior reads and writes. Valid during the callbacks on {@link MachineBehavior}.
 * Each accessor returns a view for one concern; the context and its views are valid only for the
 * same callback and must not be retained.
 */
public interface MachineBehaviorContext {
    Level level();

    BlockPos pos();

    Direction facing();

    int tier();

    /** Inventory owned by this machine, including output-role insertion. */
    MachineInventoryAccess inventory();

    /** Tanks owned by this machine. */
    FluidAccess fluids();

    /** Energy buffers, emission and bound-part supply. */
    EnergyAccess energy();

    /** Formed-layout bindings and repeat counts. */
    StructureAccess structure();

    /** Toggles, progress and the working-face flag. */
    MachinePanel panel();

    /** Interaction with blocks and item entities outside this machine. */
    WorldAccess world();

    BehaviorState state();
}
