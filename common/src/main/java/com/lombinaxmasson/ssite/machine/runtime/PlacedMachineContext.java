/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition cf23824fb676cc66f280537de606e03157b9619d (BehaviorMachineContext.java).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.api.addon.platform.BehaviorState;
import gregtech.api.addon.platform.FluidAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

final class PlacedMachineContext implements MachineBehaviorContext {
    private final MachineBlockEntity machine;
    private final MachineInventoryAccess inventory;
    private final FluidAccess fluids;
    private final EnergyAccess energy;
    private final StructureAccess structure;
    private final MachinePanel panel;
    private final WorldAccess world;

    PlacedMachineContext(
            MachineBlockEntity machine,
            MachineInventoryAccess inventory,
            FluidAccess fluids,
            EnergyAccess energy,
            StructureAccess structure,
            MachinePanel panel,
            WorldAccess world) {
        this.machine = machine;
        this.inventory = inventory;
        this.fluids = fluids;
        this.energy = energy;
        this.structure = structure;
        this.panel = panel;
        this.world = world;
    }

    @Override
    public Level level() {
        return machine.getLevel();
    }

    @Override
    public BlockPos pos() {
        return machine.getBlockPos();
    }

    @Override
    public Direction facing() {
        return machine.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
    }

    @Override
    public int tier() {
        return machine.declaration().casing().tier();
    }

    @Override
    public MachineInventoryAccess inventory() {
        return inventory;
    }

    @Override
    public FluidAccess fluids() {
        return fluids;
    }

    @Override
    public EnergyAccess energy() {
        return energy;
    }

    @Override
    public StructureAccess structure() {
        return structure;
    }

    @Override
    public MachinePanel panel() {
        return panel;
    }

    @Override
    public WorldAccess world() {
        return world;
    }

    @Override
    public BehaviorState state() {
        return machine.state();
    }
}
