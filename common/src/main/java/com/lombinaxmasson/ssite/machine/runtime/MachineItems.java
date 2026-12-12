/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition cf23824fb676cc66f280537de606e03157b9619d (BehaviorMachineItems.java).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import net.minecraft.world.item.ItemStack;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.items.ItemStackHandler;
*///?} else {
import net.minecraftforge.items.ItemStackHandler;
//?}

final class MachineItems implements MachineInventoryAccess {
    private final MachineDefinition declaration;
    private final ItemStackHandler items;

    MachineItems(MachineDefinition declaration, ItemStackHandler items) {
        this.declaration = declaration;
        this.items = items;
    }

    @Override
    public int slots() { return items.getSlots(); }

    @Override
    public ItemStack snapshot(int slot) { return items.getStackInSlot(slot).copy(); }

    @Override
    public void set(int slot, ItemStack stack) {
        items.setStackInSlot(slot, stack == null ? ItemStack.EMPTY : stack.copy());
    }

    @Override
    public ItemStack insertOutput(ItemStack stack) {
        ItemStack left = stack == null ? ItemStack.EMPTY : stack.copy();
        for (int slot = 0; slot < items.getSlots() && !left.isEmpty(); slot++) {
            if (declaration.items().get(slot).role() == MachineDefinition.SlotRole.OUTPUT)
                left = items.insertItem(slot, left, false);
        }
        for (int slot = 0; slot < items.getSlots() && !left.isEmpty(); slot++) {
            if (declaration.items().get(slot).role() == MachineDefinition.SlotRole.ANY)
                left = items.insertItem(slot, left, false);
        }
        return left;
    }
}
