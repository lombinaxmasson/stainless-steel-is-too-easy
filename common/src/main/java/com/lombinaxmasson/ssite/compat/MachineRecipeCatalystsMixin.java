package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import gregtech.compat.common.WorkstationGroup;
import gregtech.engine.recipe.RecipeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;

/** Includes the addon's custom machines in the shared EMI and JEI catalyst index. */
@Mixin(targets = "gregtech.compat.common.RecipeMachines$GroupAccumulator", remap = false)
public abstract class MachineRecipeCatalystsMixin {
    @Shadow
    abstract void add(RecipeMap map, String groupKey, ItemStack stack);

    // Add before the viewer freezes each list so the host handles grouping and deduplication.
    @Inject(method = "build", at = @At("HEAD"))
    private void ssite$addMachineCatalysts(CallbackInfoReturnable<Map<RecipeMap, List<WorkstationGroup>>> callback) {
        for (var machine : SsiteMachines.machineDefinitions()) {
            if (machine.recipeMaps().isEmpty()) continue;
            var casing = machine.casing();
            var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(SsiteAddon.MOD_ID, casing.id()));
            ItemStack stack = new ItemStack(block);
            String group = SsiteAddon.MOD_ID + ":" + (casing.machineType() == null ? casing.id() : casing.machineType());
            for (String id : machine.recipeMaps()) add(RecipeMap.RECIPE_MAPS.get(id), group, stack);
        }
    }
}
