package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.machine.LargeProcessReactorStructure;
import gregtech.content.blockentity.machine.AddonEnergyPartBlockEntity;
import gregtech.content.blockentity.machine.MultiblockPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Binds the drive socket's face and model to the controller's formed structure. */
@Mixin(value = AddonEnergyPartBlockEntity.class, remap = false)
public abstract class ProcessReactorDriveMixin extends MultiblockPortBlockEntity {
    protected ProcessReactorDriveMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Inject(method = "inputSide", at = @At("HEAD"), cancellable = true)
    private void ssite$driveSide(Direction side, CallbackInfoReturnable<Boolean> cir) {
        if (!ssite$isDrive()) return;
        BlockPos pos = controllerPos();
        if (side == null || level == null || pos == null || !level.hasChunkAt(pos) || !hasFormedController()) {
            cir.setReturnValue(false);
            return;
        }
        BlockState controller = level.getBlockState(pos);
        cir.setReturnValue(controller.hasProperty(HorizontalDirectionalBlock.FACING)
                && side == controller.getValue(HorizontalDirectionalBlock.FACING).getCounterClockWise());
    }

    @Inject(method = "getUpdatePacket()Lnet/minecraft/network/protocol/game/ClientboundBlockEntityDataPacket;",
            at = @At("RETURN"), cancellable = true)
    private void ssite$driveDesignPacket(CallbackInfoReturnable<ClientboundBlockEntityDataPacket> cir) {
        // The host's energy-only part skips live packets but the joined OBJ needs its inherited design update.
        if (cir.getReturnValue() == null && ssite$isDrive())
            cir.setReturnValue(ClientboundBlockEntityDataPacket.create(this));
    }

    @Unique
    private boolean ssite$isDrive() {
        var id = BuiltInRegistries.BLOCK.getKey(getBlockState().getBlock());
        return id.getNamespace().equals("ssite") && id.getPath().equals(LargeProcessReactorStructure.KU_IN);
    }
}
