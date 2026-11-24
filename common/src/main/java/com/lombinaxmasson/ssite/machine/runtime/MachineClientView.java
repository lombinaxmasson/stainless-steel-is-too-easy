/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

/**
 * Machine state synchronized for rendering.
 * Only keys listed by {@code MachineDefinition.Builder.clientState} are present.
 * A missing named field reads as zero, false or an empty string.
 * A key that was not declared throws.
 */
public interface MachineClientView {
    String addonId();

    /** The declared machine type. */
    String machineType();

    int getInt(String key);

    long getLong(String key);

    boolean getBoolean(String key);

    String getString(String key);
}
