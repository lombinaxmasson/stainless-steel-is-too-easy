package com.lombinaxmasson.ssite.chemistry;

import com.lombinaxmasson.ssite.media.RecordServer;
import gregtech.api.addon.platform.AddonRecipes;
import gregtech.engine.recipe.MachineRecipeAdapter;
import gregtech.engine.recipe.Recipe;
import gregtech.engine.recipe.RecipeMap;

import java.util.Arrays;
import java.util.List;

import static com.lombinaxmasson.ssite.chemistry.RecipeRegistration.material;

/**
 * GT6CE 1.0.7 {@code RecipeMap.containsInput(...)} ignores display fluids and
 * {@code RecipeMap.findRecipe(...)} checks static rows before dynamic providers.
 * Both nickel routes need indexed inputs and a decision at lookup time.
 */
final class NickelElectrolysis {
    static final String ELECTROWIN = "m7/nickel-electrowin";
    static final String STAMPER = "m8-01/nickel-stamper";

    private NickelElectrolysis() {}

    static boolean register(RecipeDeclaration declaration, AddonRecipes.Line line) {
        Recipe recipe = batch(line);
        if (declaration.label().equals(ELECTROWIN)) {
            // Either solid reserves the sulfate while the other inputs or the track are missing.
            var master = material(RecordManufacturing.CUT_MASTER).getItem();
            var plate = material(RecordManufacturing.NICKEL_PLATE).getItem();
            recipe.withRuntimeResolver(items -> {
                for (var stack : items) {
                    if (!stack.isEmpty() && (stack.is(master) || stack.is(plate))) return null;
                }
                return recipe;
            });
        } else {
            var provider = RecordDynamicRecipes.provider(line, declaration.trackSource(), RecordServer::track);
            recipe.withRuntimeResolver(items -> {
                var resolved = provider.find(items, List.of());
                return resolved == null ? null : batch(resolved);
            });
        }
        return MachineRecipeAdapter.addStatic(RecipeMap.RECIPE_MAPS.get(declaration.map()), recipe,
                MachineRecipeAdapter.SOURCE_ADDON) != null;
    }

    private static Recipe batch(AddonRecipes.Line line) {
        int[] chances = line.outputChances();
        var recipe = new Recipe(line.itemInputs(), line.itemOutputs(), null,
                chances == null ? null : Arrays.stream(chances).asLongStream().toArray(),
                line.fluidInputs(), line.fluidOutputs(), line.duration(), line.energyPerTick(), line.special())
                .withCatalystInputs(line.keptInputs());
        recipe.mCanBeBuffered = false;
        return recipe;
    }
}
