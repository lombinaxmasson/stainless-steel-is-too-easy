package com.lombinaxmasson.ssite.chemistry;

import java.util.Locale;

import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.dust;
import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.item;
import static com.lombinaxmasson.ssite.chemistry.ChemistryRecipes.row;

/**
 * Nd:YAG doping, crystal growth and optical forming.
 *
 * <p>Both cuts produce rough blanks. Only the coated parts can enter the module and
 * head recipes in {@link PrecisionRecipes}.</p>
 */
public final class OpticsRecipes {
    private static final String ROD = "laserRod";
    private static final String ROD_BLANK = "laserRodBlank";
    private static final String ROD_POLISHED = "laserRodPolished";
    private static final String LENS = "opticalLens";
    private static final String LENS_BLANK = "opticalLensBlank";
    private static final String LENS_POLISHED = "opticalLensPolished";

    private OpticsRecipes() {}

    static void add() {
        doping();
        crystal();
        forming();
    }

    private static void doping() {
        // The oxide dust size selects the batch without a selector circuit.
        row("gt.recipe.mixer", "m9-10/nd-yag-doping")
                .in(dust("YttriumAluminiumGarnet", 63), dust("NeodymiumOxide", 1))
                .out(dust("NeodymiumYAG", 64))
                .add(200, 64);
        row("gt.recipe.mixer", "m9-10/nd-yag-doping/small")
                .in(dust("YttriumAluminiumGarnet", 8), item("dustTiny", "NeodymiumOxide", 1))
                .out(dust("NeodymiumYAG", 8))
                .add(60, 64);
    }

    private static void crystal() {
        row("gt.recipe.crystallisationcrucible", "m9-10/boule/neodymium-yag")
                .in(dust("NeodymiumYAG", 1))
                .fluidIn("GenGas_Argon", 1000)
                .out(item("crystalBoule", "NeodymiumYAG", 1))
                .add(4800, 64);
    }

    private static void forming() {
        // Coolant selects the cut without occupying a second item slot on the saw.
        row("gt.recipe.cutter", "m9-10/cut-neodymium-yag")
                .in(item("crystalBoule", "NeodymiumYAG", 1))
                .fluidIn("GenLiquid_UltrapureWater", 1000)
                .out(item(ROD_BLANK, "NeodymiumYAG", 4), item(LENS_BLANK, "NeodymiumYAG", 1))
                .add(240, 64);
        // One module and three heads need 4.25 U of blanks, more than a single 4 U boule.
        row("gt.recipe.cutter", "m9-10/cut-neodymium-yag/lenses")
                .in(item("crystalBoule", "NeodymiumYAG", 2))
                .fluidIn("GenLiquid_FilteredWater", 2000)
                .out(item(ROD_BLANK, "NeodymiumYAG", 1), item(LENS_BLANK, "NeodymiumYAG", 5))
                .add(480, 64);
        for (String abrasive : new String[]{"Alumina", "CeriumOxide"}) {
            String slug = abrasive.toLowerCase(Locale.ROOT);
            polish("m9-10/polish-rod/" + slug, ROD_BLANK, ROD_POLISHED, abrasive);
            polish("m9-10/polish-lens/" + slug, LENS_BLANK, LENS_POLISHED, abrasive);
        }
        // Antireflection coating turns the polished parts into the final optical ids.
        row("ssite.recipe.vacuum_coater", "m9-10/ar-coating/rod")
                .in(item(ROD_POLISHED, "NeodymiumYAG", 1), item("dustTiny", "SiliconDioxide", 1))
                .out(item(ROD, "NeodymiumYAG", 1))
                .add(240, 48);
        row("ssite.recipe.vacuum_coater", "m9-10/ar-coating/lens")
                .in(item(LENS_POLISHED, "NeodymiumYAG", 1), item("dustTiny", "SiliconDioxide", 1))
                .out(item(LENS, "NeodymiumYAG", 1))
                .add(240, 48);
    }

    private static void polish(String label, String input, String output, String abrasive) {
        row("ssite.recipe.polisher", label)
                .in(item(input, "NeodymiumYAG", 1), dust(abrasive, 1))
                .fluidIn("GenLiquid_UltrapureWater", 1000)
                .fluidOut("GenLiquid_DirtyWater", 800)
                .out(item(output, "NeodymiumYAG", 1))
                .add(120, 32);
    }
}
