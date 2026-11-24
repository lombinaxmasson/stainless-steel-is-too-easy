package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import gregtech.engine.recipe.RecipeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/** Includes the addon's custom machines in the shared EMI and JEI catalyst index. */
@Pseudo
@Mixin(targets = {"gregtech.compat.jei.RecipeMachines", "gregtech.compat.common.RecipeMachines"}, remap = false)
public abstract class MachineRecipeCatalystsMixin {
    @Shadow
    private static void add(Map<RecipeMap, List<ItemStack>> catalysts, RecipeMap map, ItemStack stack) {
        throw new AssertionError();
    }

    @Inject(method = "collect", at = @At("RETURN"))
    private static void ssite$addMachineCatalysts(CallbackInfoReturnable<Map<RecipeMap, List<ItemStack>>> callback) {
        Map<RecipeMap, List<ItemStack>> catalysts = callback.getReturnValue();
        for (var machine : SsiteMachines.machineDefinitions()) {
            if (machine.recipeMaps().isEmpty()) continue;
            var block = BuiltInRegistries.BLOCK.get(
                    ResourceLocation.fromNamespaceAndPath(SsiteAddon.MOD_ID, machine.casing().id()));
            ItemStack stack = new ItemStack(block);
            for (String id : machine.recipeMaps())
                add(catalysts, RecipeMap.RECIPE_MAPS.get(id), stack);
        }
    }
}
