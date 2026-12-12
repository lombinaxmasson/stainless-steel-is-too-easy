/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.fluids.FluidStack;
*///?} else {
import net.minecraftforge.fluids.FluidStack;
//?}

/** Compressed-gas transfer from a placed machine to its neighbour. */
public interface WorldAccess {
    /**
     * Stores {@code stack} in the compressed-gas receiver on {@code face}.
     * A single-block drum accepts on every side. A behavior machine accepts on its valve face.
     * Returns how many millibuckets that receiver stored.
     * A missing receiver, a pipe, or an ordinary tank accepts nothing.
     * This writes immediately. The behavior removes the fluid from its own tank.
     */
    int pushCompressedGas(Direction face, FluidStack stack);
}
