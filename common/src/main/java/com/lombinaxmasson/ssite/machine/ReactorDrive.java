package com.lombinaxmasson.ssite.machine;

import net.minecraft.core.BlockPos;

/** The host exposes a read-only input buffer to multiblock controllers. */
public interface ReactorDrive {
    boolean ssite$consumeDrive(BlockPos controller, long units, boolean execute);
}
