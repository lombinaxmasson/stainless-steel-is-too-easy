/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.api.addon.platform.InventoryAccess;
import net.minecraft.world.item.ItemStack;

/**
 * Inventory owned by a behavior machine. Valid only during the same behavior callback as its
 * context. Reads are detached snapshots; writes copy their arguments and notify the host.
 */
public interface MachineInventoryAccess extends InventoryAccess {
    /** Puts {@code stack} into output slots, then slots that allow either role. Returns what did not fit. */
    ItemStack insertOutput(ItemStack stack);
}
