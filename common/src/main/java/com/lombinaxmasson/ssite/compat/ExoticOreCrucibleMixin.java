package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.material.ExoticOreGate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * GT6CE 1.0.10 {@code CrucibleItemInput.parse} admits ores independently of recipe-map removals.
 * Reject only unrefined feed here, leaving metal powders, ingots and recovered parts meltable.
 */
@Mixin(targets = "gregtech.engine.machine.crucible.CrucibleItemInput", remap = false)
public abstract class ExoticOreCrucibleMixin {
    @Inject(method = "parse", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ssite$requireExoticRefining(ItemStack stack, CallbackInfoReturnable<List<?>> result) {
        if (ExoticOreGate.blocks(stack)) result.setReturnValue(List.of());
    }
}
