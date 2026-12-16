package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.LogisticsDevice;
import com.lombinaxmasson.ssite.machine.ReactorInstruments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static com.lombinaxmasson.ssite.machine.LogisticsDevice.*;
import static com.lombinaxmasson.ssite.machine.LogisticsSettings.SIGNAL;

class LogisticsBlock extends MachineBlock {
    static final IntegerProperty LAMP = IntegerProperty.create("lamp", 0, 4);
    private final VoxelShape x, z;

    static MachineBlock create(MachineDefinition def, Properties props) {
        if (ReactorInstruments.ID.equals(def.casing().machineType())) return new ReactorInstrumentBlock(def, props);
        var device = LogisticsDevice.find(def.casing().machineType());
        if (device == null) return new MachineBlock(def, MachineStructure.hasLayout(def), props);
        if (device == PROCESS_INTERLOCK) return new Monitor(def, props);
        return new LogisticsBlock(def, props, device);
    }

    private LogisticsBlock(MachineDefinition def, Properties props, LogisticsDevice device) {
        super(def, false, props.noOcclusion());
        x = shape(device, true);
        z = shape(device, false);
    }

    private static VoxelShape shape(LogisticsDevice device, boolean horizontal) {
        if (device == PROCESS_INTERLOCK) return Block.box(1, 1, 1, 15, 15, 15);
        var pipe = horizontal ? Block.box(0, 5, 5, 16, 11, 11) : Block.box(5, 5, 0, 11, 11, 16);
        if (device.buffer()) return Shapes.or(pipe, Block.box(1, 1, 1, 15, 15, 15), Block.box(5, 0, 5, 11, 16, 11));
        if (device.pump()) return Shapes.or(pipe, Block.box(2, 0, 2, 14, 13, 14));
        return Shapes.or(pipe, Block.box(3, 3, 3, 13, 12, 13),
                Block.box(5, 12, 5, 11, device == BATCH_DIVERTER ? 16 : 15, 11));
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? x : z;
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return getShape(state, level, pos, context);
    }

    private static final class Monitor extends LogisticsBlock {
        Monitor(MachineDefinition def, Properties props) {
            super(def, props, PROCESS_INTERLOCK);
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            super.createBlockStateDefinition(builder);
            builder.add(LAMP);
        }

        @Override public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
            return side == state.getValue(FACING).getOpposite()
                    && level.getBlockEntity(pos) instanceof MachineBlockEntity machine
                    ? (machine.state().getInt(SIGNAL) > 0 ? 15 : 0) : 0;
        }
    }
}
