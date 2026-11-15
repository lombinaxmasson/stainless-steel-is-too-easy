package com.lombinaxmasson.ssite.material;

import gregtech.api.addon.material.MaterialDeclaration;

import java.util.List;

/** Process-specific intermediates; none has a metal form or an automatic smelting target. */
public final class ExoticMetallurgyMaterials {
    public static final List<MaterialDeclaration> MATERIALS = List.of(
            solid("NaquadahConcentrate", "Naquadah Concentrate", "Nq·Gangue", 0x465A36),
            liquid("ActivatedFluorosulfateLeach", "Activated Fluorosulfate Leach", "F·SO4·Ox(aq)", 0xC2BF4D),
            liquid("SpentFluorosulfateLeach", "Spent Fluorosulfate Leach", "F·SO4·Red(aq)", 0x8A794A),
            liquid("PurgedFluorosulfateLeach", "Purged Fluorosulfate Leach", "F·SO4·Red(aq)", 0xA6935B),
            liquid("NaquadahLeachLiquor", "Crude Naquadah Leach Liquor", "Nq·F·Impurities(aq)", 0x668635),
            liquid("ClarifiedNaquadahLiquor", "Clarified Naquadah Liquor", "Nq·F(aq)", 0x85A34F),
            solid("DefluorinatedNaquadahCake", "Defluorinated Naquadah Cake", "Nq·O", 0x758666),
            liquid("NaquadahNitrateLiquor", "Low-Fluoride Naquadah Nitrate Liquor", "Nq·NO3(aq)", 0x9AB783),
            liquid("NaquadahLoadedTodga", "Naquadah-Loaded TODGA", "Nq·TODGA·Impurities", 0x9BA75F),
            liquid("WashedNaquadahTodga", "Washed Naquadah-Loaded TODGA", "Nq·TODGA", 0xAFBF78),
            liquid("PureNaquadahSolution", "Purified Naquadah Strip Solution", "Nq(aq)", 0xB5D69B),
            solid("NaquadahOxide", "Purified Naquadah Oxide", "NqO", 0x78906C),
            solid("CrudeNaquadah", "Crude Naquadah Metal", "Nq·Impurities", 0x50684A),
            liquid("DiethyleneGlycol", "Diethylene Glycol", "C4H10O3", 0xDAE4E6),
            solid("DiglycolicAcid", "Diglycolic Acid", "C4H6O5", 0xECEDE2),
            liquid("DiglycolylChloride", "Diglycolyl Chloride", "C4H4Cl2O3", 0xE4DCA9),
            liquid("Dioctylamine", "Di-n-octylamine", "C16H35N", 0xDBCCA6),
            liquid("Todga", "Tetraoctyl Diglycolamide (TODGA)", "C36H72N2O3", 0xECE2AB),
            liquid("TodgaSolvent", "Conditioned TODGA Extraction Solvent", "TODGA·Diluent", 0xF0EBC9),
            liquid("SpentTodgaSolvent", "Spent TODGA Extraction Solvent", "TODGA·Diluent·Impurities", 0xB3A773),
            solid("WetDuraniumFeed", "Wet Duranium Oxide Feed", "Dn·O·H2O", 0x648E8E),
            solid("DryDuraniumFeed", "Dry Duranium Fluoride Feed", "DnF6", 0x9BC4C2),
            solid("DuraniumSaltCake", "Duranium Reduction Salt Cake", "Dn·3CaF2", 0x879C88),
            solid("DuraniumSponge", "Washed Duranium Sponge", "Dn", 0x6AABAB),
            solid("LithiumFluoride", "Lithium Fluoride", "LiF", 0xE8DFEE),
            solid("HydratedFluorideSalt", "Unconditioned Fluoride Salt Blend", "LiF·NaF·2KF·H2O", 0xC8C4D8),
            solid("DryFluorideSalt", "Dry Fluoride Salt Blend", "LiF·NaF·2KF", 0xDBD8E6),
            salt("PurifiedFluorideSalt", "Purified Fluoride Carrier Salt", "LiF·NaF·2KF", 0xDFD7AC),
            salt("ContaminatedFluorideSalt", "Contaminated Fluoride Carrier Salt", "LiF·NaF·2KF·Impurities", 0xA59A73),
            solid("FluorideSaltResidue", "Fluoride Salt Purification Residue", "Fluoride·Impurities", 0x7D7763),
            solid("TriniumConcentrate", "Trinium Concentrate", "Ke·Gangue", 0x7A8D9C),
            liquid("TriniumLeachLiquor", "Trinium Chloride Leach Liquor", "Ke·Cl(aq)", 0x7DADC4),
            solid("TriniumHydroxide", "Washed Trinium Hydroxide", "Ke·OH", 0xB6C7D1),
            solid("CrudeTrinium", "Crude Trinium Metal", "Ke·Impurities", 0x758A9C),
            gas("CrudeTriniumIodide", "Crude Trinium Iodide Vapor", "KeI2·Impurities", 0x8A648D),
            gas("TriniumIodide", "Purified Trinium Iodide Vapor", "KeI2", 0xB593BD),
            solid("TriniumDeposit", "Porous Trinium Deposit", "Ke·OccludedGas", 0xB7CAD6),
            solid("DegassedTrinium", "Degassed Trinium Compact", "Ke", 0x9BBBD0)
    );

    private ExoticMetallurgyMaterials() {}

    private static MaterialDeclaration solid(String name, String display, String formula, int color) {
        return MaterialDeclaration.builder(name).displayName(display).chemicalFormula(formula)
                .color(color).dust().build();
    }

    private static MaterialDeclaration liquid(String name, String display, String formula, int color) {
        return MaterialDeclaration.builder(name).displayName(display).chemicalFormula(formula)
                .color(color).meltingPointKelvin(250).boilingPointKelvin(1200).density(1.2F).liquid().build();
    }

    private static MaterialDeclaration gas(String name, String display, String formula, int color) {
        return MaterialDeclaration.builder(name).displayName(display).chemicalFormula(formula)
                .color(color).meltingPointKelvin(300).boilingPointKelvin(600).density(0.01F).gas().build();
    }

    private static MaterialDeclaration salt(String name, String display, String formula, int color) {
        return MaterialDeclaration.builder(name).displayName(display).chemicalFormula(formula)
                .color(color).meltingPointKelvin(728).boilingPointKelvin(1600).density(2.0F).liquid().build();
    }
}
