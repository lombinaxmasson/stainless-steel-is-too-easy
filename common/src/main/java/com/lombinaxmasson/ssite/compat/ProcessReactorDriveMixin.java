package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.machine.LargeProcessReactorStructure;
import com.lombinaxmasson.ssite.machine.ReactorDrive;
import gregtech.api.energy.EnergyInput;
import gregtech.content.data.GregTechTags;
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
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Binds the drive socket's face and model to the controller's formed structure. */
@Mixin(value = AddonEnergyPartBlockEntity.class, remap = false)
public abstract class ProcessReactorDriveMixin extends MultiblockPortBlockEntity implements ReactorDrive {
    @Shadow private long inputStored;
    @Shadow private EnergyInput input() { throw new AssertionError(); }
    @Shadow private boolean acceptsInput(GregTechTags.Tag type, Direction side) { throw new AssertionError(); }
    @Unique private long ssite$inputTick = Long.MIN_VALUE;
    @Unique private long ssite$received;

    protected ProcessReactorDriveMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    // GT6CE 1.0.10 requires a condition on every input part. The reactor instead spends KU
    // together with the other utilities, after the complete batch preflight.
    @Inject(method = "drainCondition", at = @At("HEAD"), cancellable = true)
    private void ssite$variableDrive(CallbackInfo ci) {
        if (ssite$isDrive()) ci.cancel();
    }

    @Override public boolean ssite$consumeDrive(BlockPos controller, long units, boolean execute) {
        if (units < 1 || units > inputStored || !ssite$isDrive() || level == null || level.isClientSide
                || !controller.equals(controllerPos()) || !hasFormedController()) return false;
        if (execute) {
            inputStored -= units;
            setChanged();
        }
        return true;
    }

    @Inject(method = "doInject", at = @At("HEAD"), cancellable = true)
    private void ssite$admitDrive(GregTechTags.Tag type, Direction side, long size, long amount, boolean execute,
                                  CallbackInfoReturnable<Long> cir) {
        if (!ssite$isDrive()) return;
        cir.setReturnValue(0L);
        if (level == null || level.isClientSide || amount < 1 || size == Long.MIN_VALUE || size == 0
                || !acceptsInput(type, side)) return;
        long magnitude = Math.abs(size), tick = level.getGameTime();
        long used = tick == ssite$inputTick ? ssite$received : 0;
        long available = Math.min(input().rangeMax() - used, input().capacity() - inputStored);
        long accepted = Math.min(amount, Math.max(0, available) / magnitude);
        if (execute && accepted > 0) {
            inputStored += accepted * magnitude;
            ssite$inputTick = tick;
            ssite$received = used + accepted * magnitude;
            setChanged();
        }
        cir.setReturnValue(accepted);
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
        return id.getNamespace().equals("ssite") && LargeProcessReactorStructure.isKuIn(id.getPath());
    }
}
