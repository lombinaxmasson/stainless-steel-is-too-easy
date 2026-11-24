package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.ObjMultiblocks;
import gregtech.engine.multiblock.MultiblockToolTarget;
import gregtech.engine.multiblock.tracking.TrackedMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class MachineControllerBlockEntity extends MachineBlockEntity implements TrackedMultiblock, MultiblockToolTarget {
    MachineControllerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public boolean containsToolPosition(BlockPos pos) {
        return ObjMultiblocks.containsToolPosition(this, pos);
    }

    @Override
    public long useMultiblockTool(UseOnContext context, List<Component> messages) {
        return ObjMultiblocks.useMultiblockTool(this, context, messages);
    }
}
