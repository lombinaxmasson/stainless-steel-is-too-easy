/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition 781bf1b2 and cf23824f (BehaviorMachineBlock.java).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.machine.HeatTransportConnections;
import com.lombinaxmasson.ssite.machine.HeatTransportMachines;
import gregtech.content.block.machine.GTFacingMachineBlock;
import gregtech.content.block.machine.MachineRotationType;
import gregtech.api.addon.platform.AddonTool;
import gregtech.api.addon.platform.AddonTools;
import gregtech.engine.machine.MachineSpec;
import gregtech.engine.material.GTMaterialRegistry;
import gregtech.engine.tool.GTToolHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
//? if >=1.21.1 {
/*import gregtech.engine.tool.ToolInteractions;
import net.minecraft.world.ItemInteractionResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
*///?} else {
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
//?}

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** Single-block shell for an addon behavior machine. The addon does not subclass it. */
public class MachineBlock extends GTFacingMachineBlock implements gregtech.engine.multiblock.StructurePreviewSource {
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    private static final VoxelShape[] PIPE_SHAPES = pipeShapes();
    private final MachineDefinition declaration;
    private final boolean controller;
    private Supplier<BlockEntityType<?>> beType = () -> null;

//? if >=1.21.1 {
/*    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        return ToolInteractions.toItemResult(use(state, level, pos, player, hand, hit));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return use(state, level, pos, player, InteractionHand.MAIN_HAND, hit);
    }
*///?}

//? if <1.21.1 {
    @Override
//?}
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        InteractionResult tool = toolClick(level, pos, player, hand, hit);
        if (tool != InteractionResult.PASS) return tool;
        if (MachineRotationType.handleWrench(state, level, pos, player, hand, hit, FACING, MachineRotationType.HORIZONTAL))
            return InteractionResult.sidedSuccess(level.isClientSide);
        BlockEntity entity = level.getBlockEntity(pos);
        if (!(entity instanceof MachineBlockEntity machine)) return InteractionResult.PASS;
        if (machine.tanks() > 0) {
            ItemStack held = player.getItemInHand(hand);
//? if >=1.21.1 {
/*            IFluidHandlerItem container = held.getCapability(Capabilities.FluidHandler.ITEM);
*///?} else {
            IFluidHandlerItem container = held.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).resolve().orElse(null);
//?}
            if (container != null) {
                if (!level.isClientSide) pour(player, hand, machine.fluidHandler(hit.getDirection()), container);
                return InteractionResult.sidedSuccess(level.isClientSide);
            }
        }
        if (!level.isClientSide && machine.onUse(player, hand)) return InteractionResult.sidedSuccess(false);
        if (!level.isClientSide && player instanceof ServerPlayer server) machine.openMenu(server);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void pour(Player player, InteractionHand hand, IFluidHandler tank, IFluidHandlerItem container) {
        if (tank == null) return;
        var available = container.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
        if (available.isEmpty()) return;
        int accepted = tank.fill(available, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0) return;
        var drained = container.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty()) return;
        tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
        player.setItemInHand(hand, container.getContainer());
    }

    public MachineBlock(MachineDefinition declaration, boolean controller, Properties properties) {
        super(spec(declaration), properties);
        this.declaration = declaration;
        this.controller = controller;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH)
                .setValue(LIT, false).setValue(RUNNING, false));
    }

    private static MachineSpec spec(MachineDefinition declaration) {
        var material = GTMaterialRegistry.get(declaration.casing().material());
        return new MachineSpec(declaration.casing().id(), material.getLocalName(), material.getColor(),
                0, 0, declaration.casing().machineType(), 5.0F, 5.0F);
    }

    public MachineDefinition declaration() { return declaration; }

    @Override
    public boolean isSignalSource(BlockState state) {
        return declaration().signalOutput();
    }

    public void setBeType(Supplier<BlockEntityType<?>> supplier) { this.beType = supplier; }

    /** The type assigned after registration, or null before it. */
    @Nullable public BlockEntityType<?> blockEntityType() { return beType.get(); }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, RUNNING);
    }

    @Nullable
    @Override
    public MachineBlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return createEntity(beType.get(), pos, state);
    }

    static MachineBlockEntity createEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        return ((MachineBlock) state.getBlock()).controller
                ? new MachineControllerBlockEntity(type, pos, state) : new MachineBlockEntity(type, pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != beType.get()) return null;
        return (lvl, pos, blockState, be) -> MachineBlockEntity.serverTick(lvl, pos, blockState, (MachineBlockEntity) be);
    }

    /** A recognized tool asks the behavior before a wrench can rotate the block. */
    private static InteractionResult toolClick(Level level, BlockPos pos, Player player,
                                               InteractionHand hand, BlockHitResult hit) {
        ItemStack held = player.getItemInHand(hand);
        AddonTool tool = knownTool(held);
        if (tool == null || !(level.getBlockEntity(pos) instanceof MachineBlockEntity machine))
            return InteractionResult.PASS;
        if (!machine.onTool(tool, player, hand, machine.clickedFace(hit.getDirection()))) return InteractionResult.PASS;
        if (!level.isClientSide) {
            EquipmentSlot slot = hand == InteractionHand.OFF_HAND ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
            GTToolHelper.damageForToolClickReturn(held, 10_000L, player, slot);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static AddonTool knownTool(ItemStack held) {
        if (held == null || held.isEmpty()) return null;
        for (AddonTool tool : AddonTool.values()) if (AddonTools.matches(held, tool)) return tool;
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player player && level.getBlockEntity(pos) instanceof MachineBlockEntity machine)
            machine.rememberPlacer(player);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide && level.getBlockEntity(pos) instanceof MachineBlockEntity machine)
            machine.dropContents();
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public boolean hasDynamicShape() {
        return HeatTransportConnections.isType(this, HeatTransportMachines.DUCT) || super.hasDynamicShape();
    }
    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HeatTransportConnections.isType(this, HeatTransportMachines.DUCT)
                ? PIPE_SHAPES[HeatTransportConnections.mask(level, pos)] : super.getShape(state, level, pos, context);
    }
    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return HeatTransportConnections.isType(this, HeatTransportMachines.DUCT)
                ? PIPE_SHAPES[HeatTransportConnections.mask(level, pos)] : super.getCollisionShape(state, level, pos, context);
    }
    @Override public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return HeatTransportConnections.isType(this, HeatTransportMachines.DUCT)
                ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
    }
    @Override public int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return HeatTransportConnections.isType(this, HeatTransportMachines.DUCT)
                ? 0 : super.getLightBlock(state, level, pos);
    }
    private static VoxelShape[] pipeShapes() {
        VoxelShape[] shapes = new VoxelShape[64];
        for (int mask = 0; mask < shapes.length; mask++) {
            VoxelShape shape = Shapes.box(.20, .20, .20, .80, .80, .80);
            for (Direction d : Direction.values()) if ((mask & 1 << d.get3DDataValue()) != 0) {
                shape = Shapes.or(shape, Shapes.box(d == Direction.WEST ? 0 : .20,
                        d == Direction.DOWN ? 0 : .20, d == Direction.NORTH ? 0 : .20,
                        d == Direction.EAST ? 1 : .80, d == Direction.UP ? 1 : .80,
                        d == Direction.SOUTH ? 1 : .80));
            }
            shapes[mask] = shape.optimize();
        }
        return shapes;
    }
}
