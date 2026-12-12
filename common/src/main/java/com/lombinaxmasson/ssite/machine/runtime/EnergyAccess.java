/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.api.energy.EnergyTransfer;
import gregtech.api.energy.EnergyType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import javax.annotation.Nullable;

/**
 * Energy buffers and emission for one behavior machine.
 * Obtained through {@link MachineBehaviorContext#energy()} and valid only during the same
 * behavior callback as its context. Every operation executes immediately on the server.
 * <p>
 * Negative unit amounts, negative packet counts, zero-sized nonempty packets and overflowing
 * requests throw before the machine changes. Implementations must check these conditions before
 * changing machine state and must never report more transferred units than the request.
 * Emission methods return exact {@link EnergyTransfer} accounting built from the packets the host
 * actually accepted, so {@link EnergyTransfer#transferredUnits()} is authoritative.
 */
public interface EnergyAccess {
    /**
     * Energy stored in the main input, in the machine's energy unit.
     * A machine that declares no main input returns 0. {@link #generateMain} and the emission
     * methods still move energy. The auxiliary buffer is {@link #auxiliaryStored(EnergyType)}.
     */
    long mainStored();

    /** Removes all requested units from the main input, or returns false without removing any. */
    boolean consumeMain(long units);

    /**
     * Adds as much of {@code units} as the main buffer can hold.
     * The buffer is the declared capacity, or the rated input maximum when that capacity is 0.
     * A machine with no main input holds one full output packet ({@code maxSize} times {@code maxAmount}).
     * Returns how much was stored.
     */
    long generateMain(long units);

    /** Main buffer cap. Zero means the machine still drains its rated input each tick. */
    long mainCapacity();

    /** Changes {@link #mainCapacity()} for later ticks and for the cap at the end of this tick. */
    void setMainCapacity(long units);

    /** Auxiliary buffer for {@code type}, in that energy's unit. An unknown type, or a machine with no auxiliary input, is 0. */
    long auxiliaryStored(EnergyType type);

    /** Removes all requested units from the auxiliary buffer of {@code type}, or returns false without removing any. */
    boolean consumeAuxiliary(EnergyType type, long units);

    /**
     * Pushes {@code packetCount} packets of {@code packetSize} out of the declared output faces.
     * Spends {@code abs(packetSize)} energy units for each packet a neighbor accepts.
     * The result contains whole packets only. A request above the declared maximum throws.
     */
    EnergyTransfer emitFromFaces(long packetSize, long packetCount);

    /**
     * Sends {@code packetCount} packets of {@code packetSize} to the block entity at {@code target},
     * entering it through {@code side}. It uses the declared output type and packet limits and
     * spends {@code abs(packetSize)} stored units for each packet the target accepts.
     * The declared controller output faces are not used. On a multiblock the structure must be
     * formed and {@code side} must identify an adjacent owned output part (or the controller);
     * that part's role and per-cell face rules still apply. On a single-block machine a null
     * {@code side} means no side.
     * A target in an unloaded chunk, without a block entity, or with no energy receiver accepts
     * nothing. A request above the declared maximum throws.
     */
    EnergyTransfer emitTo(BlockPos target, @Nullable Direction side, long packetSize, long packetCount);
}
