package com.lombinaxmasson.ssite.material;

import gregtech.api.addon.platform.AddonItems;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/** Keeps unrefined exotic ores out of crucibles while allowing refined metal recycling. */
public final class ExoticOreGate {
    private static final Set<String> ORE_FORMS = Set.of(
            "ore", "oreRaw", "oreDense", "oreVanillastone", "oreSmall", "blockRaw", "rockGt",
            "crushed", "crushedTiny", "crushedPurified", "crushedPurifiedTiny",
            "crushedCentrifuged", "crushedCentrifugedTiny");
    private static final Set<String> ORE_METALS = Set.of(
            "Naquadah", "NaquadahEnriched", "Naquadria", "Trinium", "DuraniumElemental", "Duranium");
    private static final Set<String> COMPOUNDS = Set.of(
            "DiduraniumTrioxide", "DuraniumHexafluoride", "DuraniumHexachloride",
            "DuraniumHexabromide", "DuraniumHexaiodide", "DuraniumHexaastatide");

    private ExoticOreGate() {}

    public static boolean blocks(String prefix, String material) {
        return COMPOUNDS.contains(material) || ORE_FORMS.contains(prefix) && ORE_METALS.contains(material);
    }

    public static boolean blocks(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        var composition = AddonItems.composition(stack);
        return composition.units().stream().anyMatch(part -> blocks(composition.prefix(), part.material()));
    }
}
