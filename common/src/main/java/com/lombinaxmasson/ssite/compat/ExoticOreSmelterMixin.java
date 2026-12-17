package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.material.ExoticOreGate;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/**
 * GT6CE 1.0.10 {@code MoltenMetalUnitRecipes.collect} admits purified ores into dynamic smelting rules.
 * Mark gated feed as handled so registration drops it instead of publishing a static fallback.
 */
@Mixin(targets = "gregtech.content.recipe.MoltenMetalUnitRecipes", remap = false)
public abstract class ExoticOreSmelterMixin {
    @Inject(method = "collect", at = @At("HEAD"), cancellable = true, remap = false)
    private static void ssite$requireExoticRefining(ItemStack input, @Coerce Object output,
                                                   long ticks, long power, Predicate<ItemStack> proof,
                                                   CallbackInfoReturnable<Boolean> result) {
        if (ExoticOreGate.blocks(input)) result.setReturnValue(true);
    }
}
