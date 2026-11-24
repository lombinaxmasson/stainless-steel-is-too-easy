package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.machine.runtime.MachineControllerBlockEntity;
import gregtech.content.blockentity.machine.MultiblockPortBlockEntity;
import gregtech.engine.inventory.MultiblockMenuAccess;
import gregtech.engine.multiblock.MultiblockMenus;
import gregtech.engine.multiblock.tracking.StructureWatchIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Routes valid part interactions to the controller's normal local menu. */
@Mixin(value = MultiblockMenus.class, remap = false)
public abstract class MachineMultiblockMenusMixin {
    @Shadow
    private static boolean reservedItem(ItemStack held) {
        throw new AssertionError();
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private static void ssite$useController(Player player, InteractionHand hand, BlockPos part,
                                            CallbackInfoReturnable<InteractionResult> cir) {
        if (player.isSpectator() || player.isSecondaryUseActive() || reservedItem(player.getItemInHand(hand))) return;
        var level = player.level();
        if (!level.hasChunkAt(part)) return;
        if (level.isClientSide) {
            if (level.getBlockEntity(part) instanceof MultiblockPortBlockEntity port && port.hasFormedController()
                    && port.sensorTarget() instanceof MachineControllerBlockEntity)
                cir.setReturnValue(InteractionResult.SUCCESS);
            return;
        }
        if (!(player instanceof ServerPlayer server) || !(level instanceof ServerLevel world)
                || !(StructureWatchIndex.formedController(world, part) instanceof MachineControllerBlockEntity machine)
                || machine.getBlockPos().equals(part) || !level.mayInteract(player, part)
                || !level.mayInteract(player, machine.getBlockPos())) return;
        var access = new MultiblockMenuAccess(machine);
        if (!access.fromPart(part) || !access.stillValid(player)) return;
        var previousMenu = server.containerMenu;
        machine.openMenu(server);
        if (server.containerMenu == previousMenu) return;
        if (!(server.containerMenu instanceof MultiblockMenuAccess.Host menu)
                || !menu.multiblockMenuAccess().fromPart(part)) {
            server.closeContainer();
            cir.setReturnValue(InteractionResult.FAIL);
        } else {
            cir.setReturnValue(InteractionResult.CONSUME);
        }
    }
}
