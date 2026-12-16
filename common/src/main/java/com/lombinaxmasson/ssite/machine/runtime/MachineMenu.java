/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import com.lombinaxmasson.ssite.machine.LogisticsSettings;
import com.lombinaxmasson.ssite.machine.ExoticProcessCore;
import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.lombinaxmasson.ssite.machine.LargeProcessReactorPanel;
import gregtech.engine.inventory.MultiblockMenuAccess;
import gregtech.engine.stack.StackCompat;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.SlotItemHandler;
*///?} else {
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.items.SlotItemHandler;
//?}

import java.util.List;

/** One menu for every custom machine. Slot positions come from the declaration. */
public final class MachineMenu extends AbstractContainerMenu implements MultiblockMenuAccess.Host {
    private static final int PLAYER_SLOTS = 36;
    private final MachineBlockEntity machine;
    private final ContainerData data;
    private final ContainerData logistics;
    private final MultiblockMenuAccess menuAccess;
    private final int machineSlots;

    public MachineMenu(int id, Inventory inventory, FriendlyByteBuf buffer) {
        this(id, inventory, clientMachine(inventory, buffer));
    }

    public MachineMenu(int id, Inventory inventory, MachineBlockEntity machine) {
        super(PlatformMachineMenus.TYPE.get(), id);
        this.machine = machine;
        this.data = inventory.player.level().isClientSide
                ? new SimpleContainerData(MachineMenuData.valueCount(machine.tanks())) : machine.menuData();
        this.menuAccess = new MultiblockMenuAccess(machine);
        addDataSlots(new MachineMenuData(data));
        if (LogisticsDevice.find(machine.machineType()) != null) {
            logistics = inventory.player.level().isClientSide ? new SimpleContainerData(LogisticsSettings.FIELDS)
                    : new ContainerData() {
                @Override public int get(int index) { return machine.logisticsValue(index); }
                @Override public void set(int index, int value) {}
                @Override public int getCount() { return LogisticsSettings.FIELDS; }
            };
            addDataSlots(new MachineMenuData(logistics));
        } else logistics = null;
        MachineDefinition declaration = machine.declaration();
        for (int slot = 0; slot < declaration.items().size(); slot++) {
            var placed = declaration.items().get(slot);
            int index = slot;
            boolean output = placed.role() == MachineDefinition.SlotRole.OUTPUT;
            addSlot(new SlotItemHandler(machine.inventory(), slot, placed.x(), placed.y()) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return !output && machine.behaviorAllows(index, stack);
                }
                @Override public void setChanged() {
                    super.setChanged();
                    if (machine.getLevel() != null && !machine.getLevel().isClientSide) machine.setChanged();
                }
            });
        }
        machineSlots = declaration.items().size();
        int x = 8 + (ReactorTier.of(machine.machineType()) == null ? 0 : LargeProcessReactorPanel.WING);
        int y = declaration.playerInventoryY();
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, x + column * 18, y + row * 18));
        }
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, x + column * 18, y + 58));
    }

    private static MachineBlockEntity clientMachine(Inventory inventory, FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        if (entity instanceof MachineBlockEntity machine) return machine;
        throw new IllegalStateException("No ssite machine at " + pos);
    }

    public MachineBlockEntity machine() { return machine; }
    public int logisticsValue(int index) { return logistics == null ? 0 : logistics.get(index); }
    public int machineSlotCount() { return machineSlots; }
    public long storedEnergy() { return MachineMenuData.storedEnergy(data, machine.tanks()); }
    public float progress() { return data.get(MachineMenuData.PROGRESS) / 1000.0F; }
    public boolean isOn(int toggle) { return (data.get(MachineMenuData.TOGGLES) & (1 << toggle)) != 0; }
    public int tankAmount(int tank) { return data.get(MachineMenuData.AMOUNT_START + tank); }

    public FluidStack tankFluid(int tank) {
        int id = data.get(MachineMenuData.fluidStart(machine.tanks()) + tank);
        if (id < 0 || tankAmount(tank) <= 0) return FluidStack.EMPTY;
        var fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.byId(id);
        return fluid == null ? FluidStack.EMPTY : new FluidStack(fluid, tankAmount(tank));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player)) return false;
        if (ReactorTier.of(machine.machineType()) != null)
            return !player.isSpectator() && !player.level().isClientSide && player.mayBuild()
                    && !machine.isRemoved() && player.containerMenu == this
                    && ExoticProcessCore.select(machine.machineType(), machine.state(), id);
        if (logistics != null) return !player.isSpectator() && !player.level().isClientSide
                && player.mayBuild() && !machine.isRemoved() && machine.logisticsButton(id);
        return machine.flip(id);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < machineSlots
                ? moveItemStackTo(stack, machineSlots, machineSlots + PLAYER_SLOTS, true)
                : moveToMachine(stack, slots, machineSlots);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return menuAccess.stillValid(player);
    }

    @Override public MultiblockMenuAccess multiblockMenuAccess() { return menuAccess; }

    private static boolean moveToMachine(ItemStack stack, List<Slot> slots, int machineSlots) {
        boolean moved = false;
        // Keep native merge-before-empty order, but apply the slot's admission rule to both passes.
        if (stack.isStackable())
            for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) {
                Slot slot = slots.get(i);
                ItemStack existing = slot.getItem();
                if (existing.isEmpty() || !slot.mayPlace(stack)) continue;
                if (!StackCompat.sameItem(existing, stack)) continue;
                // These menus' limits are pure; do not invoke Forge's clear/simulate/restore probe.
                int limit = Math.min(slot.getMaxStackSize(), stack.getMaxStackSize());
                int count = Math.min(stack.getCount(), limit - existing.getCount());
                if (count <= 0) continue;
                stack.shrink(count);
                existing.grow(count);
                slot.setChanged();
                moved = true;
            }
        if (!stack.isEmpty())
            for (int i = 0; i < machineSlots; i++) {
                Slot slot = slots.get(i);
                if (slot.hasItem() || !slot.mayPlace(stack)) continue;
                int count = Math.min(stack.getCount(), Math.min(slot.getMaxStackSize(), stack.getMaxStackSize()));
                if (count <= 0) continue;
                slot.setByPlayer(stack.split(count));
                slot.setChanged();
                moved = true;
                break; // As in native moveItemStackTo, fill at most one empty slot per invocation.
            }
        return moved;
    }
}
