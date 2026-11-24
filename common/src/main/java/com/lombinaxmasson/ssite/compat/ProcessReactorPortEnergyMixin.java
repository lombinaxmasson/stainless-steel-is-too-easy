package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.machine.LargeProcessReactorStructure;
import gregtech.content.blockentity.machine.MultiblockPortBlockEntity;
import gregtech.content.data.GregTechTags;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

/** The host's controller-backed energy rules restrict faces but share the controller's energy types. */
@Mixin(value = MultiblockPortBlockEntity.class, remap = false)
public abstract class ProcessReactorPortEnergyMixin {
    @Unique private boolean ssite$matchesEnergy(GregTechTags.Tag type) {
        var part = (MultiblockPortBlockEntity) (Object) this;
        var id = BuiltInRegistries.BLOCK.getKey(part.getBlockState().getBlock());
        if (!id.getNamespace().equals("ssite")) return true;
        return switch (id.getPath()) {
            case LargeProcessReactorStructure.EU_IN -> GregTechTags.Energy.EU.equals(type);
            case LargeProcessReactorStructure.HU_IN -> GregTechTags.Energy.HU.equals(type);
            default -> true;
        };
    }

    @Inject(method = "getEnergyTypes", at = @At("RETURN"), cancellable = true)
    private void ssite$advertisePortType(Direction side, CallbackInfoReturnable<Collection<GregTechTags.Tag>> cir) {
        var types = cir.getReturnValue();
        if (types.stream().anyMatch(t -> !ssite$matchesEnergy(t)))
            cir.setReturnValue(types.stream().filter(this::ssite$matchesEnergy).toList());
    }

    @Inject(method = "isEnergyType", at = @At("HEAD"), cancellable = true)
    private void ssite$checkPortType(GregTechTags.Tag type, Direction side, boolean emitting,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (!ssite$matchesEnergy(type)) cir.setReturnValue(false);
    }

    @Inject(method = "doInject", at = @At("HEAD"), cancellable = true)
    private void ssite$acceptPortType(GregTechTags.Tag type, Direction side, long size, long packets,
                                      boolean execute, CallbackInfoReturnable<Long> cir) {
        if (!ssite$matchesEnergy(type)) cir.setReturnValue(0L);
    }
}
