/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition cf23824fb676cc66f280537de606e03157b9619d (BehaviorMachineIOPorts.java).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.api.machine.MachineFace;
import gregtech.api.multiblock.PortChannel;
import com.lombinaxmasson.ssite.machine.runtime.MachineTanks.Tank;
import gregtech.engine.energy.FaceConfig;
import gregtech.engine.multiblock.MultiblockLayout;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
*///?} else {
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
//?}

/** The item and fluid handlers for a behavior machine and its structure ports. */
final class MachineIOPorts {
    private final MachineBlockEntity machine;
    private final MachineDefinition declaration;
    private final MachineBehavior behavior;
    private final MachineBehaviorContext context;
    private final ItemStackHandler items;
    private final MachineTanks fluidAccess;
    private final Tank[] tanks;
    private final PipeItems pipeItems = new PipeItems();
    private final IFluidHandler pipeFluids;
    private final IItemHandler[] itemSides = new IItemHandler[6];
    private final IFluidHandler[] fluidSides = new IFluidHandler[6];
//? if <1.21.1 {
    private final LazyOptional<IItemHandler> itemCap = LazyOptional.of(() -> pipeItems);
    private final LazyOptional<IFluidHandler> fluidCap = LazyOptional.of(this::fluids);
    @SuppressWarnings("unchecked")
    private final LazyOptional<IItemHandler>[] sidedItemCaps = new LazyOptional[6];
    @SuppressWarnings("unchecked")
    private final LazyOptional<IFluidHandler>[] sidedFluidCaps = new LazyOptional[6];
//?}

    MachineIOPorts(MachineBlockEntity machine, MachineDefinition declaration, MachineBehavior behavior,
                           MachineBehaviorContext context, ItemStackHandler items, MachineTanks fluidAccess) {
        this.machine = machine;
        this.declaration = declaration;
        this.behavior = behavior;
        this.context = context;
        this.items = items;
        this.fluidAccess = fluidAccess;
        this.tanks = fluidAccess.entries();
        this.pipeFluids = behavior instanceof LogisticsBehavior flow && tanks.length > 0
                ? new LogisticsPort(context, flow.device(), null) : new PipeFluids();
    }

    IItemHandler items() { return pipeItems; }
    IFluidHandler fluids() { return pipeFluids; }

    /** Unsided when {@code side} is null or the machine declares no {@code MachineIo}. A closed face is null. */
    @Nullable
    IItemHandler itemHandler(@Nullable Direction side) {
        if (side == null || declaration.io() == null) return pipeItems;
        int rel = machine.relative(side);
        boolean insert = FaceConfig.has(declaration.itemInputFaces(), rel);
        boolean extract = FaceConfig.has(declaration.itemOutputFaces(), rel);
        if (!insert && !extract) return null;
        IItemHandler cached = itemSides[rel];
        if (cached == null) itemSides[rel] = cached = new PipeItems(faceAt(rel), insert, extract);
        return cached;
    }

    /** Unsided when {@code side} is null or the machine declares no {@code MachineIo}. A closed face is null. */
    @Nullable
    IFluidHandler fluidHandler(@Nullable Direction side) {
        if (tanks.length == 0) return null;
        if (side == null || declaration.io() == null) return pipeFluids;
        int rel = machine.relative(side);
        boolean fill = FaceConfig.has(declaration.fluidInputFaces(), rel);
        boolean drain = FaceConfig.has(declaration.fluidOutputFaces(), rel);
        if (!fill && !drain) return null;
        IFluidHandler cached = fluidSides[rel];
        if (cached == null) fluidSides[rel] = cached = behavior instanceof LogisticsBehavior flow
                ? new LogisticsPort(context, flow.device(), faceAt(rel)) : new PipeFluids(fill, drain);
        return cached;
    }

    private static MachineFace faceAt(int relative) {
        for (MachineFace face : MachineFace.values()) if (face.index() == relative) return face;
        return MachineFace.FRONT;
    }

//? if <1.21.1 {
    LazyOptional<IItemHandler> itemCapability(@Nullable Direction side) {
        if (side == null || declaration.io() == null) return itemCap;
        int rel = machine.relative(side);
        if (machine.itemHandler(side) == null) return LazyOptional.empty();
        if (sidedItemCaps[rel] == null) {
            IItemHandler handler = itemSides[rel];
            sidedItemCaps[rel] = LazyOptional.of(() -> handler);
        }
        return sidedItemCaps[rel];
    }

    @Nullable
    LazyOptional<IFluidHandler> fluidCapability(@Nullable Direction side) {
        if (machine.fluidHandler(side) == null) return null;
        if (side == null || declaration.io() == null) return fluidCap;
        int rel = machine.relative(side);
        if (sidedFluidCaps[rel] == null) {
            IFluidHandler handler = fluidSides[rel];
            sidedFluidCaps[rel] = LazyOptional.of(() -> handler);
        }
        return sidedFluidCaps[rel];
    }

    void invalidateCaps() {
        itemCap.invalidate();
        fluidCap.invalidate();
        for (int i = 0; i < sidedItemCaps.length; i++) {
            if (sidedItemCaps[i] != null) sidedItemCaps[i].invalidate();
            if (sidedFluidCaps[i] != null) sidedFluidCaps[i].invalidate();
        }
    }

//?}

    private boolean insertable(int slot) {
        var role = declaration.items().get(slot).role();
        return role == MachineDefinition.SlotRole.INPUT || role == MachineDefinition.SlotRole.ANY;
    }

    private boolean extractable(int slot) {
        var role = declaration.items().get(slot).role();
        return role == MachineDefinition.SlotRole.OUTPUT || role == MachineDefinition.SlotRole.ANY;
    }

    private boolean canFill(int tank, FluidStack stack) {
        return stack != null && !stack.isEmpty() && tankAllows(tank, true)
                && behavior.canFill(context, tank, stack.getFluid());
    }

    private boolean drainable(int tank) {
        var role = declaration.fluids().get(tank).role();
        return role == MachineDefinition.SlotRole.OUTPUT || role == MachineDefinition.SlotRole.ANY;
    }

    private final class PipeItems implements IItemHandler {
        @Nullable private final MachineFace face;
        private final boolean allowInsert;
        private final boolean allowExtract;

        private PipeItems() { this(null, true, true); }

        private PipeItems(@Nullable MachineFace face, boolean allowInsert, boolean allowExtract) {
            this.face = face;
            this.allowInsert = allowInsert;
            this.allowExtract = allowExtract;
        }

        @Override public int getSlots() { return items.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack == null || stack.isEmpty() || !isItemValid(slot, stack)) return stack;
            return items.insertItem(slot, stack, simulate);
        }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return allowExtract && extractable(slot) ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }
        @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) {
            return allowInsert && insertable(slot) && behavior.canInsert(context, slot, stack, face);
        }
    }

    private final class PipeFluids implements IFluidHandler {
        private final boolean allowFill;
        private final boolean allowDrain;

        private PipeFluids() { this(true, true); }

        private PipeFluids(boolean allowFill, boolean allowDrain) {
            this.allowFill = allowFill;
            this.allowDrain = allowDrain;
        }

        @Override public int getTanks() { return tanks.length; }
        @Override public FluidStack getFluidInTank(int tank) { return tanks[tank].copy(); }
        @Override public int getTankCapacity(int tank) { return tanks[tank].capacity; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return allowFill && canFill(tank, stack);
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (!allowFill || resource == null || resource.isEmpty()) return 0;
            for (int tank = 0; tank < tanks.length; tank++) {
                if (!canFill(tank, resource)) continue;
                int taken = fluidAccess.fill(tank, resource, action.simulate());
                if (taken > 0) return taken;
            }
            return 0;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!allowDrain || resource == null || resource.isEmpty()) return FluidStack.EMPTY;
            for (int tank = 0; tank < tanks.length; tank++) {
                if (!drainable(tank) || tanks[tank].fluid != resource.getFluid()) continue;
                FluidStack drained = tanks[tank].drain(resource.getAmount(), action.simulate());
                if (!action.simulate() && !drained.isEmpty()) machine.setChanged();
                return drained;
            }
            return FluidStack.EMPTY;
        }
        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            if (!allowDrain) return FluidStack.EMPTY;
            for (int tank = 0; tank < tanks.length; tank++) {
                if (!drainable(tank)) continue;
                FluidStack drained = tanks[tank].drain(maxDrain, action.simulate());
                if (!drained.isEmpty()) {
                    if (!action.simulate()) machine.setChanged();
                    return drained;
                }
            }
            return FluidStack.EMPTY;
        }
    }

    private static boolean itemInput(MultiblockLayout.Role role) {
        return role != null && role.allows(PortChannel.ITEM_INPUT);
    }

    private static boolean itemOutput(MultiblockLayout.Role role) {
        return role != null && role.allows(PortChannel.ITEM_OUTPUT);
    }

    private static boolean fluidInput(MultiblockLayout.Role role) {
        return role != null && role.allows(PortChannel.FLUID_INPUT);
    }

    private static boolean fluidOutput(MultiblockLayout.Role role) {
        return role != null && role.allows(PortChannel.FLUID_OUTPUT);
    }

    private boolean itemSlotAllows(int slot, boolean input) {
        if (slot < 0 || slot >= declaration.items().size()) return false;
        var role = declaration.items().get(slot).role();
        return role == MachineDefinition.SlotRole.ANY
                || role == (input ? MachineDefinition.SlotRole.INPUT : MachineDefinition.SlotRole.OUTPUT);
    }

    private boolean tankAllows(int tank, boolean input) {
        if (tank < 0 || tank >= declaration.fluids().size()) return false;
        var role = declaration.fluids().get(tank).role();
        return role == MachineDefinition.SlotRole.ANY
                || role == (input ? MachineDefinition.SlotRole.INPUT : MachineDefinition.SlotRole.OUTPUT);
    }

    IItemHandler portItems(MultiblockLayout.Role role, MachineFace face) {
        if (!itemInput(role) && !itemOutput(role)) return null;
        return new IItemHandler() {
            @Override public int getSlots() { return items.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return isItemValid(slot, stack) ? items.insertItem(slot, stack, simulate) : stack;
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return itemOutput(role) && itemSlotAllows(slot, false)
                        ? items.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) {
                return itemInput(role) && itemSlotAllows(slot, true) && items.isItemValid(slot, stack)
                        && behavior.canInsert(context, slot, stack, face);
            }
        };
    }

    IFluidHandler portFluids(MultiblockLayout.Role role) {
        if (behavior instanceof LogisticsBehavior) return null;
        if ((!fluidInput(role) && !fluidOutput(role)) || tanks.length == 0) return null;
        return new IFluidHandler() {
            @Override public int getTanks() { return tanks.length; }
            @Override public FluidStack getFluidInTank(int tank) { return tanks[tank].copy(); }
            @Override public int getTankCapacity(int tank) { return tanks[tank].capacity; }
            @Override public boolean isFluidValid(int tank, FluidStack stack) {
                return fluidInput(role) && canFill(tank, stack);
            }
            @Override public int fill(FluidStack stack, FluidAction action) {
                if (!fluidInput(role) || stack == null || stack.isEmpty()) return 0;
                int remaining = stack.getAmount();
                int filled = 0;
                for (int tank = 0; tank < tanks.length && remaining > 0; tank++) {
                    if (!canFill(tank, stack)) continue;
                    var offer = stack.copy();
                    offer.setAmount(remaining);
                    int taken = fluidAccess.fill(tank, offer, action.simulate());
                    filled += taken;
                    remaining -= taken;
                }
                return filled;
            }
            @Override public FluidStack drain(FluidStack stack, FluidAction action) {
                if (!fluidOutput(role) || stack == null || stack.isEmpty()) return FluidStack.EMPTY;
                return drainMatching(stack.getFluid(), stack.getAmount(), action.simulate());
            }
            @Override public FluidStack drain(int amount, FluidAction action) {
                if (!fluidOutput(role) || amount <= 0) return FluidStack.EMPTY;
                return drainMatching(null, amount, action.simulate());
            }
            private FluidStack drainMatching(Fluid fluid, int amount, boolean simulate) {
                FluidStack out = FluidStack.EMPTY;
                int remaining = amount;
                for (int tank = 0; tank < tanks.length && remaining > 0; tank++) {
                    if (!tankAllows(tank, false)) continue;
                    if (fluid != null && tanks[tank].fluid != fluid) continue;
                    if (!out.isEmpty() && tanks[tank].fluid != out.getFluid()) continue;
                    FluidStack got = tanks[tank].drain(remaining, simulate);
                    if (got.isEmpty()) continue;
                    if (out.isEmpty()) out = got.copy();
                    else out.grow(got.getAmount());
                    remaining -= got.getAmount();
                }
                if (!simulate && !out.isEmpty()) machine.setChanged();
                return out;
            }
        };
    }

    IFluidHandler portFluidTank(MultiblockLayout.Role role, int tank) {
        if (behavior instanceof LogisticsBehavior) return null;
        if (tank < 0 || tank >= tanks.length) return null;
        return new IFluidHandler() {
            public int getTanks() { return 1; }
            public FluidStack getFluidInTank(int index) { return index == 0 ? tanks[tank].copy() : FluidStack.EMPTY; }
            public int getTankCapacity(int index) { return index == 0 ? tanks[tank].capacity : 0; }
            public boolean isFluidValid(int index, FluidStack stack) {
                return index == 0 && fluidInput(role) && canFill(tank, stack);
            }
            public int fill(FluidStack stack, FluidAction action) {
                return isFluidValid(0, stack) ? fluidAccess.fill(tank, stack, action.simulate()) : 0;
            }
            public FluidStack drain(FluidStack stack, FluidAction action) {
                return !stack.isEmpty() && stack.getFluid() == tanks[tank].fluid ? drain(stack.getAmount(), action) : FluidStack.EMPTY;
            }
            public FluidStack drain(int amount, FluidAction action) {
                return fluidOutput(role) && tankAllows(tank, false) ? fluidAccess.drain(tank, amount, action.simulate()) : FluidStack.EMPTY;
            }
        };
    }

}
