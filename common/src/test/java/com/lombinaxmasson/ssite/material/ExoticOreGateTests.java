package com.lombinaxmasson.ssite.material;

import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Protects the ore/refined-metal boundary and the matching datapack filters. */
public final class ExoticOreGateTests {
    private ExoticOreGateTests() {}

    public static void main(String[] args) throws Exception {
        Path repo = Path.of(args.length == 0 ? "" : args[0]);
        for (String metal : List.of("Naquadah", "NaquadahEnriched", "Naquadria", "Trinium",
                "DuraniumElemental", "Duranium")) {
            for (String prefix : List.of("oreRaw", "blockRaw", "oreDense", "oreVanillastone", "rockGt",
                    "crushed", "crushedTiny", "crushedPurified", "crushedPurifiedTiny",
                    "crushedCentrifuged", "crushedCentrifugedTiny"))
                check(ExoticOreGate.blocks(prefix, metal), prefix + " must require refining: " + metal);
            for (String prefix : List.of("dust", "dustTiny", "ingot", "nugget", "scrapGt", "plate", "stick"))
                check(!ExoticOreGate.blocks(prefix, metal), "Refined metal must remain recyclable: " + metal);
        }
        for (String compound : List.of("DiduraniumTrioxide", "DuraniumHexafluoride", "DuraniumHexachloride",
                "DuraniumHexabromide", "DuraniumHexaiodide", "DuraniumHexaastatide"))
            check(ExoticOreGate.blocks("dust", compound), "Compound bypass: " + compound);
        check(!ExoticOreGate.blocks("crushed", "Iron"), "Other ores retain host behavior");
        check(!ExoticOreGate.blocks("dust", "Titanium"), "Other metal processing is unaffected");

        Path data = repo.resolve("common/src/main/resources/data/ssite");
        Set<String> raw = tagValues(data.resolve("tags/items/exotic_unrefined_feed.json"));
        Set<String> refined = tagValues(data.resolve("tags/items/exotic_refined_metals.json"));
        check(raw.contains("#gt6ce:crushed_tiny/trinium"), "Tiny ores participate in removal matching");
        for (String material : List.of("naquadah_enriched", "duranium_elemental")) {
            check(raw.contains("#gt6ce:crushed/" + material), "Canonical host ore tag: " + material);
            check(refined.contains("#gt6ce:dust/" + material), "Canonical host refined tag: " + material);
        }
        for (String material : List.of("diduranium_trioxide", "duranium_hexafluoride",
                "duranium_hexachloride", "duranium_hexabromide", "duranium_hexaiodide",
                "duranium_hexaastatide"))
            check(raw.contains("#gt6ce:material/" + material), "Canonical host compound tag: " + material);
        check(!raw.contains("#gt6ce:material/trinium"), "The raw tag must not classify finished metal as ore");
        check(refined.contains("#gt6ce:dust_div72/naquadah"), "Fractional metal byproducts are gated");
        check(refined.stream().noneMatch(value -> value.contains("crushed") || value.contains("ore_")),
                "Ore-to-ore processing must not match the refined output filter");
        for (String map : List.of("anvil", "mortar", "crusher", "sharpener", "shredder", "sifter",
                "steamcracking", "electrolyzer", "cruciblesmelting", "byproductlist")) {
            var rule = JsonParser.parseString(Files.readString(data.resolve(
                    "recipes/remove_" + map + "_exotic_ore_shortcuts.json"))).getAsJsonObject();
            check(rule.get("map").getAsString().equals("gt.recipe." + map), "Exact host map required");
            check(rule.getAsJsonArray("item_inputs").get(0).getAsJsonObject().get("tag").getAsString()
                    .equals("ssite:exotic_unrefined_feed"), "Removal must require unrefined feed");
            check(rule.getAsJsonArray("item_outputs").get(0).getAsJsonObject().get("tag").getAsString()
                    .equals("ssite:exotic_refined_metals"), "Removal must require refined output");
        }
        System.out.println("ExoticOreGateTests: ore, compound, recycling and removal boundaries passed.");
    }

    private static Set<String> tagValues(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject().getAsJsonArray("values")
                .asList().stream().map(value -> value.getAsJsonObject().get("id").getAsString())
                .collect(Collectors.toSet());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
