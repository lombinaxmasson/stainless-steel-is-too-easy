package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.ReactorInstruments;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static com.lombinaxmasson.ssite.machine.ReactorInstruments.MODE;
import static com.lombinaxmasson.ssite.machine.ReactorInstruments.SIGNAL;

/** A full mounting face accepts a lever. Suppress conduction between neighboring channels. */
final class ReactorInstrumentBlock extends MachineBlock {
    ReactorInstrumentBlock(MachineDefinition definition, Properties properties) {
        super(definition, false, properties.isRedstoneConductor((state, level, pos) -> false));
        registerDefaultState(defaultBlockState().setValue(MODE, ReactorInstruments.Mode.TEMPERATURE));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(MODE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, face)
                : super.getStateForPlacement(context);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                           InteractionHand hand, BlockHitResult hit) {
        // Keep the readout from consuming the click that places a lever or a wire.
        if (player.getItemInHand(hand).getItem() instanceof BlockItem) return InteractionResult.PASS;
        return super.use(state, level, pos, player, hand, hit);
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player)
            player.displayClientMessage(Component.translatable("ssite.reactor_instrument.hint"), true);
    }

    // A comparator reads the strength from the front like any other wire. A container-style
    // analog override would expose it to comparators on every side.
    @Override public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        if (side != state.getValue(FACING).getOpposite() || !state.getValue(MODE).sensor()) return 0;
        return level.getBlockEntity(pos) instanceof MachineBlockEntity meter ? meter.state().getInt(SIGNAL) : 0;
    }
}
