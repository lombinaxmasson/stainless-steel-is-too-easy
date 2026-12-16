package com.lombinaxmasson.ssite.chemistry;

import com.lombinaxmasson.ssite.machine.ExoticProcessCatalog;
import com.lombinaxmasson.ssite.machine.ReactorTier;

import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.*;

/** Exotic-element separation: ore feeds, reagent manufacture and closed carrier loops. */
public final class ExoticMetallurgyRecipes {
    private ExoticMetallurgyRecipes() {}

    static void add() {
        oreFeeds();
        todga();
        naquadah();
        fluorideCarrier();
        duranium();
        trinium();
        processDisplays();
    }

    private static void oreFeeds() {
        // Every concentrate carries one metal unit. Tiny ores therefore require nine pieces.
        for (String prefix : new String[]{"crushed", "crushedPurified", "crushedCentrifuged",
                "crushedTiny", "crushedPurifiedTiny", "crushedCentrifugedTiny"}) {
            int count = prefix.endsWith("Tiny") ? 9 : 1;
            for (String material : new String[]{"Naquadah", "NaquadahEnriched", "Naquadria"}) {
                row("ssite.recipe.hydrometallurgical_tank", "exotic/naquadah-feed-" + material + "-" + prefix)
                        .in(item(prefix, material, count))
                        .out(dust("NaquadahConcentrate", 1))
                        .fluidIn("GenLiquid_SulfuricAcid", 250)
                        .fluidOut("GenLiquid_DirtyWater", 250)
                        .add(160, 32);
            }
            row("ssite.recipe.hydrometallurgical_tank", "exotic/trinium-feed-" + prefix)
                    .in(item(prefix, "Trinium", count))
                    .out(dust("TriniumConcentrate", 1))
                    .fluidIn("GenGas_HydrochloricAcid", 250)
                    .fluidOut("GenLiquid_DirtyWater", 250)
                    .add(160, 32);
            for (String material : new String[]{"DuraniumElemental", "Duranium"}) {
                row("ssite.recipe.hydrometallurgical_tank", "exotic/duranium-feed-" + material + "-" + prefix)
                        .in(item(prefix, material, count))
                        .out(material.equals("Duranium") ? item("dustTiny", "WetDuraniumFeed", 7)
                                : dust("WetDuraniumFeed", 1))
                        .fluidIn("GenLiquid_SulfuricAcid", 1000)
                        .fluidOut("GenLiquid_DirtyWater", 1000)
                        .add(200, 32);
            }
        }
    }

    private static void todga() {
        row("ssite.recipe.stirred_reactor", "exotic/diethylene-glycol")
                .in(circuit(14))
                .fluidIn("GenLiquid_EthyleneGlycol", 2000)
                .fluidOut("GenLiquid_DiethyleneGlycol", 1000, "DistW", 1000)
                .keep(0).add(200, 64);
        row("ssite.recipe.stirred_reactor", "exotic/diglycolic-acid")
                .in(dust("Platinum", 1))
                .fluidIn("GenLiquid_DiethyleneGlycol", 1000, "Oxygen", 2000)
                .out(dust("DiglycolicAcid", 1))
                .fluidOut("DistW", 2000)
                .keep(0).add(240, 128);
        row("ssite.recipe.stirred_reactor", "exotic/diglycolyl-chloride")
                .in(dust("DiglycolicAcid", 1))
                .fluidIn("GenGas_Phosgene", 2000)
                .fluidOut("GenLiquid_DiglycolylChloride", 1000, "CarbonDioxide", 2000,
                        "GenGas_HydrochloricAcid", 2000)
                .add(240, 128);
        row("ssite.recipe.stirred_reactor", "exotic/dioctylamine")
                .in(dust("Nickel", 1), circuit(14))
                .fluidIn("GenLiquid_Octanol", 2000, "GenGas_Ammonia", 1000)
                .fluidOut("GenLiquid_Dioctylamine", 1000, "DistW", 2000)
                .keep(0, 1).add(240, 128);
        row("ssite.recipe.stirred_reactor", "exotic/todga-synthesis")
                .fluidIn("GenLiquid_DiglycolylChloride", 1000, "GenLiquid_Dioctylamine", 2000)
                .fluidOut("GenLiquid_Todga", 1000, "GenGas_HydrochloricAcid", 2000)
                .add(400, 192);
        row("gt.recipe.mixer", "exotic/todga-conditioning")
                .fluidIn("GenLiquid_Todga", 250, "GenLiquid_Polyalphaolefin", 750)
                .fluidOut("GenLiquid_TodgaSolvent", 1000)
                .add(120, 64);
    }

    private static void naquadah() {
        row("gt.recipe.mixer", "exotic/leach-makeup")
                .in(dust("FerricChloride", 1))
                .fluidIn("GenLiquid_SulfuricAcid", 500, "GenGas_HydrogenFluoride", 250,
                        "GenLiquid_DeionizedWater", 250)
                .fluidOut("GenLiquid_ActivatedFluorosulfateLeach", 1000)
                .add(200, 96);
        row("gt.recipe.centrifuge", "exotic/leach-purge")
                .fluidIn("GenLiquid_SpentFluorosulfateLeach", 1000)
                .fluidOut("GenLiquid_PurgedFluorosulfateLeach", 900, "GenLiquid_DirtyWater", 100)
                .add(200, 96);
        row("ssite.recipe.stirred_reactor", "exotic/leach-reactivation")
                .fluidIn("GenLiquid_PurgedFluorosulfateLeach", 900, "Oxygen", 500,
                        "GenGas_HydrogenFluoride", 250)
                .fluidIn("GenLiquid_SulfuricAcid", 100)
                .fluidOut("GenLiquid_ActivatedFluorosulfateLeach", 900, "GenLiquid_DirtyWater", 100)
                .add(300, 192);
        row("ssite.recipe.hydrometallurgical_tank", "exotic/naquadah-clarification")
                .in(dust("SodiumHydroxide", 1))
                .fluidIn("GenLiquid_NaquadahLeachLiquor", 1000)
                .fluidOut("GenLiquid_ClarifiedNaquadahLiquor", 1000, "GenLiquid_DirtyWater", 250)
                .add(200, 128);
        row("ssite.recipe.hydrometallurgical_tank", "exotic/naquadah-defluorination")
                .in(dust("Quicklime", 1))
                .fluidIn("GenLiquid_ClarifiedNaquadahLiquor", 1000)
                .out(dust("DefluorinatedNaquadahCake", 1), item("dustTiny", "Fluorite", 1))
                .fluidOut("GenLiquid_DirtyWater", 1000)
                .add(240, 32);
        row("ssite.recipe.hydrometallurgical_tank", "exotic/naquadah-nitrate-conversion")
                .in(dust("DefluorinatedNaquadahCake", 1))
                .fluidIn("GenLiquid_NitricAcid", 1000)
                .fluidOut("GenLiquid_NaquadahNitrateLiquor", 1000)
                .add(200, 32);
        row("ssite.recipe.mixer_settler", "exotic/naquadah-todga-loading")
                .fluidIn("GenLiquid_NaquadahNitrateLiquor", 1000, "GenLiquid_TodgaSolvent", 1000)
                .fluidOut("GenLiquid_NaquadahLoadedTodga", 1000, "GenLiquid_DirtyWater", 1000)
                .add(300, 192);
        row("ssite.recipe.mixer_settler", "exotic/naquadah-todga-scrubbing")
                .fluidIn("GenLiquid_NaquadahLoadedTodga", 1000, "GenLiquid_NitricAcid", 250)
                .fluidOut("GenLiquid_WashedNaquadahTodga", 1000, "GenLiquid_DirtyWater", 250)
                .add(240, 128);
        row("ssite.recipe.mixer_settler", "exotic/naquadah-stripping")
                .fluidIn("GenLiquid_WashedNaquadahTodga", 1000, "GenLiquid_UltrapureWater", 1000)
                .fluidOut("GenLiquid_PureNaquadahSolution", 1000, "GenLiquid_SpentTodgaSolvent", 1000)
                .add(300, 192);
        row("gt.recipe.centrifuge", "exotic/todga-regeneration")
                .fluidIn("GenLiquid_SpentTodgaSolvent", 1000)
                .fluidOut("GenLiquid_TodgaSolvent", 950, "GenLiquid_DirtyWater", 50)
                .add(240, 128);
        row("ssite.recipe.calcining_furnace", "exotic/naquadah-oxide")
                .in(circuit(14))
                .fluidIn("GenLiquid_PureNaquadahSolution", 1000)
                .out(dust("NaquadahOxide", 1))
                .fluidOut("DistW", 1000)
                .keep(0).add(240, 192);
        row("ssite.recipe.process_furnace", "exotic/naquadah-reduction")
                .in(dust("NaquadahOxide", 1))
                .fluidIn("Hydrogen", 1000)
                .out(dust("CrudeNaquadah", 1))
                .fluidOut("DistW", 1000)
                .add(400, 256);
        row("gt.recipe.electrolyzer", "exotic/naquadah-electrorefining")
                .in(dust("CrudeNaquadah", 1))
                .fluidIn("GenLiquid_SulfuricAcid", 250)
                .out(dust("Naquadah", 1))
                .fluidOut("GenLiquid_DirtyWater", 250)
                .add(400, 256);
    }

    private static void fluorideCarrier() {
        row("ssite.recipe.stirred_reactor", "exotic/lithium-fluoride")
                .in(dust("LithiumChloride", 1))
                .fluidIn("GenGas_HydrogenFluoride", 1000)
                .out(dust("LithiumFluoride", 1))
                .fluidOut("GenGas_HydrochloricAcid", 1000)
                .add(160, 96);
        row("gt.recipe.mixer", "exotic/carrier-salt-blend")
                .in(dust("LithiumFluoride", 1), dust("SodiumFluoride", 1), dust("PotassiumFluoride", 2))
                .fluidIn("DistW", 100)
                .out(dust("HydratedFluorideSalt", 4))
                .add(160, 96);
        row("ssite.recipe.process_furnace", "exotic/carrier-salt-drying")
                .in(dust("HydratedFluorideSalt", 4))
                .fluidIn("GenGas_Argon", 250)
                .out(dust("DryFluorideSalt", 4))
                .fluidOut("GenLiquid_DirtyWater", 100)
                .add(400, 192);
        row("gt.recipe.bath", "exotic/salt-residue-recovery")
                .in(dust("FluorideSaltResidue", 3))
                .fluidIn("DistW", 750)
                .out(item("dustTiny", "SodiumFluoride", 1))
                .fluidOut("GenLiquid_DirtyWater", 750)
                .add(160, 1);
    }

    private static void duranium() {
        row("gt.recipe.bath", "exotic/duranium-oxide-hydration")
                .in(dust("DiduraniumTrioxide", 5))
                .fluidIn("DistW", 1000)
                .out(dust("WetDuraniumFeed", 2))
                .add(200, 1);
        String[] halides = {"DuraniumHexafluoride", "DuraniumHexachloride",
                "DuraniumHexabromide", "DuraniumHexaiodide"};
        String[] gases = {"GenGas_Fluorine", "GenGas_Chlorine", "GenGas_Bromine", "GenGas_Iodine"};
        for (int i = 0; i < halides.length; i++) {
            row("ssite.recipe.stirred_reactor", "exotic/duranium-halide-" + halides[i])
                    .in(dust(halides[i], 7))
                    .fluidIn("Oxygen", 750, "DistW", 500)
                    .out(dust("WetDuraniumFeed", 1))
                    .fluidOut(gases[i], 3000)
                    .add(300, 192);
        }
        row("ssite.recipe.stirred_reactor", "exotic/duranium-astatide")
                .in(dust("DuraniumHexaastatide", 7))
                .fluidIn("Oxygen", 750, "DistW", 500)
                .out(dust("WetDuraniumFeed", 1), dust("Astatine", 6))
                .add(300, 192);
        row("ssite.recipe.process_furnace", "exotic/duranium-dry-fluoride")
                .in(dust("WetDuraniumFeed", 1))
                .fluidIn("GenGas_HydrogenFluoride", 6000, "GenGas_Argon", 250)
                .out(dust("DryDuraniumFeed", 1))
                .fluidOut("GenLiquid_DirtyWater", 3000)
                .add(400, 192);
        row("gt.recipe.bath", "exotic/duranium-salt-washing")
                .in(dust("DuraniumSaltCake", 1))
                .fluidIn("GenLiquid_UltrapureWater", 1000)
                .out(dust("DuraniumSponge", 1), dust("Fluorite", 3))
                .fluidOut("GenLiquid_DirtyWater", 1000)
                .add(300, 1);
        row("ssite.recipe.process_furnace", "exotic/duranium-degassing")
                .in(dust("DuraniumSponge", 1))
                .fluidIn("GenGas_Argon", 500)
                .out(dust("DuraniumElemental", 1))
                .add(400, 256);
    }

    private static void trinium() {
        row("ssite.recipe.hydrometallurgical_tank", "exotic/trinium-leaching")
                .in(dust("TriniumConcentrate", 1))
                .fluidIn("GenGas_HydrochloricAcid", 2000)
                .fluidOut("GenLiquid_TriniumLeachLiquor", 1000)
                .add(300, 32);
        row("ssite.recipe.hydrometallurgical_tank", "exotic/trinium-precipitation")
                .in(dust("SodiumHydroxide", 2))
                .fluidIn("GenLiquid_TriniumLeachLiquor", 1000, "GenLiquid_UltrapureWater", 500)
                .out(dust("TriniumHydroxide", 1))
                .fluidOut("GenLiquid_DirtyWater", 1500)
                .add(300, 192);
        row("ssite.recipe.process_furnace", "exotic/trinium-crude-reduction")
                .in(dust("TriniumHydroxide", 1))
                .fluidIn("Hydrogen", 1000)
                .out(dust("CrudeTrinium", 1))
                .fluidOut("DistW", 1000)
                .add(400, 256);
        row("ssite.recipe.process_furnace", "exotic/trinium-iodination")
                .in(dust("CrudeTrinium", 1))
                .fluidIn("GenGas_Iodine", 1000)
                .fluidOut("GenGas_CrudeTriniumIodide", 1000)
                .add(300, 192);
        row("gt.recipe.distillationtower", "exotic/trinium-precursor-purification")
                .fluidIn("GenGas_CrudeTriniumIodide", 1000)
                .fluidOut("GenGas_TriniumIodide", 1000)
                .add(400, 256);
        row("ssite.recipe.process_furnace", "exotic/trinium-degassing")
                .in(dust("TriniumDeposit", 1))
                .fluidIn("GenGas_Argon", 500)
                .out(dust("DegassedTrinium", 1))
                .add(400, 256);
        row("gt.recipe.compressor", "exotic/trinium-densification")
                .in(dust("DegassedTrinium", 1))
                .out(item("ingot", "Trinium", 1))
                .add(400, 256);
    }

    private static void processDisplays() {
        displays(ExoticProcessCatalog.SALT, 1);
        for (ReactorTier tier : ReactorTier.values())
            for (int portions : new int[]{4, 8, 16}) displays(tier.type(), portions);
    }

    private static void displays(String type, int portions) {
        for (var base : ExoticProcessCatalog.RECIPES) {
            if (!ExoticProcessCatalog.canStart(type, base, portions)) continue;
            var recipe = ExoticProcessCatalog.scaled(base, portions);
            boolean first = portions == 1 || portions == 4 && ExoticProcessCatalog.minimum(base).type().equals(type)
                    && !ExoticProcessCatalog.canStart(ExoticProcessCatalog.SALT, base, 1);
            String id = first ? base.id() : base.id() + "-" + type + "-" + portions;
            ChemistryRecipes.Row display = row(ExoticProcessCatalog.map(type), id)
                    .in(recipe.inputs().stream().map(s -> item(s.prefix(), s.material(), s.count()))
                            .toArray(RecipeDeclaration.ItemRef[]::new))
                    .out(recipe.outputs().stream().map(s -> item(s.prefix(), s.material(), s.count()))
                            .toArray(RecipeDeclaration.ItemRef[]::new));
            for (var fluid : recipe.fluidInputs()) display.fluidIn(fluid.name(), fluid.amount());
            for (var fluid : recipe.fluidOutputs()) display.fluidOut(fluid.name(), fluid.amount());
            // The recipe viewer expects ticks, while the closed loop accumulates 20 points per nominal step.
            display.display(ExoticProcessCatalog.DIGESTER.equals(base.machine())
                    ? recipe.ticks() / 4 : recipe.ticks(), recipe.euPerTick());
        }
    }
}
