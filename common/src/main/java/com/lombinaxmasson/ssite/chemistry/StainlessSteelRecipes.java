package com.lombinaxmasson.ssite.chemistry;

import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.dust;
import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.row;

import com.lombinaxmasson.ssite.machine.ReductionFurnaceMachines;
import com.lombinaxmasson.ssite.machine.SsiteMachines;

/** M1 chromium, stainless-steel refining display rows and slag recovery. */
public final class StainlessSteelRecipes {
    private StainlessSteelRecipes() {}

    static void add() {
        ferrochromium();
        chromium();
        ferrosilicon();
        aod();
        largeAod();
        slag();
    }

    private static void ferrochromium() {
        for (String carbon : new String[]{"Carbon", "CoalCoke"}) {
            row(ReductionFurnaceMachines.MAP, "ferrochromium/" + carbon)
                    .in(dust("Chromite", 1), dust("Quicklime", 1), dust(carbon, 3))
                    .out(dust("Ferrochromium", 1))
                    .fluidOut("GenGas_CarbonMonoxide", 1000)
                    .add(200, 48);
        }
    }

    private static void chromium() {
        row("ssite.recipe.calcining_furnace", "sodium-chromate")
                .in(dust("Chromite", 1), dust("SodiumCarbonate", 2))
                .out(dust("SodiumChromate", 2), dust("Hematite", 1))
                .fluidIn("Oxygen", 3000)
                .add(160, 32);
        // The single-block bath advances on one time unit per tick.
        row("gt.recipe.bath", "sodium-dichromate")
                .in(dust("SodiumChromate", 2))
                .out(dust("SodiumDichromate", 1))
                .fluidIn("GenLiquid_SulfuricAcid", 1000)
                .add(100, 1);
        row(ReductionFurnaceMachines.MAP, "chromium-oxide/dichromate")
                .in(dust("SodiumDichromate", 1), dust("Carbon", 1))
                .out(dust("ChromiumIIIOxide", 1), dust("SodiumCarbonate", 1))
                .add(160, 32);
        row("ssite.recipe.calcining_furnace", "chromium-oxide/uvarovite")
                .in(dust("Uvarovite", 3))
                .out(dust("ChromiumIIIOxide", 1), dust("Wollastonite", 2))
                .add(128, 32);

        // The aluminate byproduct can return three caustic per batch.
        row("ssite.recipe.hydrometallurgical_tank", "ruby-chromium/Ruby")
                .in(dust("Ruby", 6), dust("SodiumHydroxide", 4))
                .out(dust("ChromiumIIIOxide", 1), dust("SodiumAluminate", 4))
                .fluidIn("DistW", 1000)
                .add(120, 32);
        row("ssite.recipe.hydrometallurgical_tank", "ruby-chromium/BalasRuby")
                .in(dust("BalasRuby", 7), dust("SodiumHydroxide", 2))
                .out(dust("ChromiumIIIOxide", 1), dust("MagnesiumOxide", 1))
                .fluidIn("DistW", 1000)
                .add(120, 32);

        row(ReductionFurnaceMachines.MAP, "chromium")
                .in(dust("ChromiumIIIOxide", 1), dust("Carbon", 1))
                .out(dust("Chromium", 2))
                .fluidOut("GenGas_CarbonMonoxide", 1000)
                .add(160, 48);
    }

    private static void ferrosilicon() {
        for (String silica : new String[]{"SiliconDioxide", "Quartzite"}) {
            row(ReductionFurnaceMachines.MAP, "ferrosilicon/" + silica)
                    .in(dust(silica, 1), dust("Iron", 1), dust("Carbon", 3))
                    .out(dust("Ferrosilicon", 1))
                    .fluidOut("GenGas_CarbonMonoxide", 1000)
                    .add(200, 48);
        }
    }

    /** Display rows for the AOD table; the converter itself refines through {@code AodConverterCore}. */
    private static void aod() {
        row(SsiteMachines.AOD_MAP, "air")
                .in(dust("CarburizedStainlessSteel", 9), dust("Ferrosilicon", 1), dust("Quicklime", 2))
                .out(dust("StainlessSteel", 5), dust("AodSlag", 4))
                .fluidIn("Air", 400)
                .display(400, 32);
        row(SsiteMachines.AOD_MAP, "argon")
                .in(dust("CarburizedStainlessSteel", 9), dust("Ferrosilicon", 1),
                        dust("Quicklime", 1), dust("Fluorite", 1))
                .out(dust("StainlessSteel", 9), dust("AodSlag", 1))
                .fluidIn("GenGas_Argon", 10)
                .display(120, 64);
        row(SsiteMachines.AOD_MAP, "316l")
                .in(dust("CarburizedStainlessSteel", 8), dust("Molybdenum", 1),
                        dust("Ferrosilicon", 1), dust("Fluorite", 1))
                .out(dust("StainlessSteel316L", 9), dust("AodSlag", 1))
                .fluidIn("GenGas_Argon", 10)
                .display(160, 64);
    }

    /** Large furnace uses piped oxygen; its argon rows consume a 1:1 O2/Ar mixture. */
    private static void largeAod() {
        row(SsiteMachines.LARGE_AOD_MAP, "oxygen")
                .in(dust("CarburizedStainlessSteel", 9), dust("Ferrosilicon", 1), dust("Quicklime", 2))
                .out(dust("StainlessSteel", 5), dust("AodSlag", 4))
                .fluidIn("Oxygen", 40).display(400, 32);
        row(SsiteMachines.LARGE_AOD_MAP, "argon")
                .in(dust("CarburizedStainlessSteel", 9), dust("Ferrosilicon", 1), dust("Quicklime", 1), dust("Fluorite", 1))
                .out(dust("StainlessSteel", 9), dust("AodSlag", 1))
                .fluidIn("Oxygen", 10).fluidIn("GenGas_Argon", 10).display(400, 32);
        row(SsiteMachines.LARGE_AOD_MAP, "316l")
                .in(dust("CarburizedStainlessSteel", 8), dust("Molybdenum", 1), dust("Ferrosilicon", 1), dust("Fluorite", 1))
                .out(dust("StainlessSteel316L", 9), dust("AodSlag", 1))
                .fluidIn("Oxygen", 10).fluidIn("GenGas_Argon", 10).display(400, 32);
    }

    private static void slag() {
        row("gt.recipe.centrifuge", "slag")
                .in(dust("AodSlag", 4))
                .out(dust("Chromite", 1), dust("Quicklime", 2), dust("SiliconDioxide", 1))
                .add(200, 16);
    }

}
