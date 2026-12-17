package com.lombinaxmasson.ssite.report;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.lombinaxmasson.ssite.chemistry.ChemistryRecipes;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.DistinctFluids;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.FluidRef;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.ItemKind;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.ItemRef;
import com.lombinaxmasson.ssite.chemistry.RecipeDeclaration.Source;
import com.lombinaxmasson.ssite.machine.ProcessMachines;
import com.lombinaxmasson.ssite.machine.ReductionFurnaceMachines;
import gregtech.api.addon.material.MaterialDeclaration;
import gregtech.api.addon.recipe.AddonCrucibleContributor;
import gregtech.api.addon.recipe.RecipeMachine;
import gregtech.api.addon.worldgen.AddonWorldgenContributor;
import gregtech.api.energy.EnergyType;

import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Checks production declarations and report semantics without bootstrapping game registries. */
public final class MaterialReportTests {
    private MaterialReportTests() {}

    public static void main(String[] args) throws Exception {
        check(args.length == 2, "expected repository path and loader name");
        Path repo = Path.of(args[0]).toAbsolutePath().normalize();
        List<RecipeDeclaration> rows = ChemistryRecipes.declarations();
        moduleOrderAndSourceLocations(repo, rows);
        timeUnitRecipesMatchHostMachines(rows);
        hostMaterialForms(rows);
        reductionFurnaceBoundary(rows);
        FirstProductTests.verify(rows);
        rareEarthLoopExpansion(rows);
        rubberAndFormingExpansion(rows);
        keptInputsAndArrayOrdering(rows);
        displayRowsRemainSeparate(rows);
        registryConditions(rows);
        vanillaItems(rows);
        chancesAndFuelQuantities(rows);
        immutableDeclarations(rows);
        repeatableDeclarations(rows);
        formingAndCatalystEvidence(rows);
        recyclingAndConditionalEvidence(rows);
        fuelAndDisplayEvidence(rows);
        thoriumFuelChain(rows);
        spentFuelChain(rows);
        blanketBreedingChain(rows);
        crystalGrowth(rows);
        precisionLaserChain(rows);
        powderManufacturingChain(rows);
        fiberOpticChain(rows);
        advancedSemiconductorChain(rows);
        craftingInputsAndRemovalRules();
        shapelessAlternativesAndUnsupportedTypes();
        processedRecipesMatchSources(repo, args[1]);
        optionalNotesAndUnknownTargets();
        malformedNotesFail();
        contributorCoverage(repo);
        recipeAuditRules();
        duplicateAuditPreservesSlotsAndConditions();
        recipeAuditCatalog(repo, args[1]);
        renderingAndDeterministicOutput(repo);
        System.out.println("MaterialReportTests: all checks passed.");
    }

    private static void hostMaterialForms(List<RecipeDeclaration> rows) {
        String tank = ProcessMachines.HYDROMETALLURGICAL_TANK.map();
        for (String source : List.of("Water", "DirtyWater")) {
            String field = source.equals("Water") ? "Water" : "GenLiquid_DirtyWater";
            var liquid = row(rows, tank, "clarified/" + source + "/VitriolOfClay");
            var alum = row(rows, tank, "clarified/" + source + "/Alum");
            check(liquid.itemInputs().isEmpty() && liquid.fluidInputs().equals(List.of(
                            new FluidRef(field, 4000), new FluidRef("GenLiquid_VitriolOfClay", 1000)))
                            && liquid.fluidOutputs().equals(alum.fluidOutputs()),
                    "liquid vitriol and alum clarify the same water batch");
        }
        var dissolve = row(rows, tank, "m7/gold-dissolve");
        var reduction = row(rows, tank, "m7/gold-reduction");
        var acid = new FluidRef("GenLiquid_ChloroauricAcid", 12000);
        check(dissolve.itemInputs().equals(List.of(material("dust", "CrudeGold", 2)))
                        && dissolve.itemOutputs().isEmpty() && dissolve.fluidOutputs().contains(acid)
                        && reduction.itemInputs().isEmpty() && reduction.fluidInputs().contains(acid)
                        && reduction.itemOutputs().equals(List.of(material("dust", "Gold", 2))),
                "two gold units pass through twelve liquid units of chloroauric acid");
        var feeds = rows.stream().filter(recipe -> recipe.label().startsWith("exotic/duranium-feed-")).toList();
        check(feeds.size() == 6 && feeds.stream().allMatch(recipe -> recipe.itemInputs().size() == 1
                        && recipe.itemInputs().get(0).material().equals("DuraniumElemental")),
                "only elemental duranium has six crushed ore forms");
    }

    private static void timeUnitRecipesMatchHostMachines(List<RecipeDeclaration> rows) {
        // GT6CE 1.0.7 supplies one TU and clears the buffer each tick on these machines.
        Set<String> timeUnitMaps = Set.of("gt.recipe.bath", "gt.recipe.autoclave",
                "gt.recipe.coagulator", "gt.recipe.generifier");
        for (RecipeDeclaration row : rows) {
            if (!row.displayOnly() && timeUnitMaps.contains(row.map())) {
                check(row.perTick() == 1, row.label() + " requires more than one TU per tick in " + row.map());
            }
        }
    }

    private static void reductionFurnaceBoundary(List<RecipeDeclaration> rows) {
        Map<String, Integer> selected = Map.of("ferrochromium/Carbon", 9600, "ferrochromium/CoalCoke", 9600,
                "ferrosilicon/SiliconDioxide", 9600, "ferrosilicon/Quartzite", 9600, "m7/lead-reduce", 19200,
                "chromium-oxide/dichromate", 5120, "m7/arsenate-reduce", 12800,
                "m7/antimonate-reduce", 12800, "chromium", 7680);
        Set<String> carbonReductions = Set.of("ferrochromium/Carbon", "ferrochromium/CoalCoke",
                "ferrosilicon/SiliconDioxide", "ferrosilicon/Quartzite", "chromium");
        var table = ReductionFurnaceMachines.recipeTable();
        var machine = (RecipeMachine) new ReductionFurnaceMachines().addonMachines().get(0);
        check(machine.recipeMap().equals(table.name()) && table.name().equals("ssite.recipe.reduction_furnace"),
                "the furnace binds its own table instead of exposing the host calciner");
        check(machine.energy().type().equals(EnergyType.HU) && machine.parallel() == 1
                        && machine.efficiency() == 10000 && !machine.constantEnergy()
                        && machine.energy().rangeMin() == 1 && machine.energy().rangeMax() == 64,
                "the furnace uses bounded heat, one batch and retained progress during supply interruptions");
        check(table.inputItems() >= 3 && table.outputItems() >= 3
                        && table.inputFluids() == 2 && table.outputFluids() >= 1,
                "the furnace can hold the full chromium charge, all three products and process gases");
        check(table.minimalInputFluids() == 0 && table.needsOutputs(),
                "gas-free charges are allowed and product space is required");
        List<RecipeDeclaration> furnaceRows = rows.stream().filter(r -> r.map().equals(table.name())).toList();
        var metalReductions = furnaceRows.stream().filter(r -> !selected.containsKey(r.label())).toList();
        check(furnaceRows.size() == 28 && metalReductions.size() == 19
                        && furnaceRows.stream().map(RecipeDeclaration::label).distinct().count() == 28,
                "carbon and metal reductions share one table");
        check(rows.stream().filter(r -> selected.containsKey(r.label())).allMatch(r -> r.map().equals(table.name())),
                "selected processes are exclusive to the reduction furnace");
        for (RecipeDeclaration recipe : furnaceRows) {
            check(!recipe.displayOnly() && recipe.keptInputs().isEmpty()
                            && recipe.itemInputs().size() <= table.inputItems()
                            && recipe.itemOutputs().size() <= table.outputItems()
                            && recipe.fluidInputs().size() <= table.inputFluids()
                            && recipe.fluidOutputs().size() <= table.outputFluids(),
                    "selected furnace process fits its executable table: " + recipe.label());
            if (!selected.containsKey(recipe.label())) {
                boolean kroll = recipe.label().endsWith("/kroll");
                var argon = new FluidRef("GenGas_Argon", 100);
                check(recipe.perTick() == (recipe.label().equals("hafnium/kroll") ? 120 : 96)
                                && recipe.fluidOutputs().equals(kroll ? List.of(argon) : List.of())
                                && recipe.fluidInputs().equals(recipe.label().equals("titanium/kroll")
                                ? List.of(new FluidRef("GenLiquid_TitaniumTetrachloride", 1000), argon)
                                : kroll ? List.of(argon) : List.of()),
                        "metal reduction heat and argon recovery: " + recipe.label());
                continue;
            }
            check(recipe.duration() * recipe.perTick() == selected.get(recipe.label())
                            && recipe.perTick() <= (recipe.label().equals("m7/lead-reduce") ? 128 : machine.energy().perTick()),
                    "batch heat remains explicit and fits the furnace rating: " + recipe.label());
            int exhaust = recipe.label().equals("m7/lead-reduce") ? 2000
                    : carbonReductions.contains(recipe.label()) ? 1000 : 0;
            List<FluidRef> expectedOutputs = exhaust > 0
                    ? List.of(new FluidRef("GenGas_CarbonMonoxide", exhaust)) : List.of();
            check(recipe.fluidInputs().isEmpty() && recipe.fluidOutputs().equals(expectedOutputs),
                    "the reductions retain their exhaust: " + recipe.label());
        }
        var roast = row(rows, "ssite.recipe.calcining_furnace", "sodium-chromate");
        check(roast.fluidInputs().equals(List.of(new FluidRef("Oxygen", 3000)))
                        && roast.duration() * roast.perTick() == 5120, "soda roast heat and oxygen");
        var calcine = row(rows, "ssite.recipe.calcining_furnace", "chromium-oxide/uvarovite");
        check(calcine.duration() * calcine.perTick() == 4096 && calcine.fluidInputs().isEmpty(),
                "dry garnet calcination");
        ItemRef chromiumOxide = material("dust", "ChromiumIIIOxide", 1);
        RecipeDeclaration dichromate = row(rows, "chromium-oxide/dichromate");
        check(dichromate.itemInputs().equals(List.of(material("dust", "SodiumDichromate", 1), material("dust", "Carbon", 1)))
                        && dichromate.itemOutputs().equals(List.of(chromiumOxide, material("dust", "SodiumCarbonate", 1))),
                "the chromite route branches into oxide and returns a share of its soda charge");
        RecipeDeclaration garnet = row(rows, "chromium-oxide/uvarovite");
        check(garnet.itemInputs().equals(List.of(material("dust", "Uvarovite", 3)))
                        && garnet.itemOutputs().equals(List.of(chromiumOxide, material("dust", "Wollastonite", 2))),
                "the garnet route feeds the shared oxide without a wet or metallic aluminium input");
        RecipeDeclaration ruby = row(rows, "ssite.recipe.hydrometallurgical_tank", "ruby-chromium/Ruby");
        RecipeDeclaration balasRuby = row(rows, "ssite.recipe.hydrometallurgical_tank", "ruby-chromium/BalasRuby");
        check(row(rows, "gt.recipe.bath", "sodium-dichromate").perTick() == 1
                        && ruby.perTick() == 32 && balasRuby.perTick() == 32,
                "dichromate uses bath time and both ruby leaches require rotation");
        check(ruby.itemInputs().equals(List.of(material("dust", "Ruby", 6), material("dust", "SodiumHydroxide", 4)))
                        && ruby.itemOutputs().equals(List.of(chromiumOxide, material("dust", "SodiumAluminate", 4)))
                        && balasRuby.itemInputs().equals(List.of(material("dust", "BalasRuby", 7), material("dust", "SodiumHydroxide", 2)))
                        && balasRuby.itemOutputs().equals(List.of(chromiumOxide, material("dust", "MagnesiumOxide", 1)))
                        && ruby.fluidInputs().equals(List.of(new FluidRef("DistW", 1000)))
                        && balasRuby.fluidInputs().equals(ruby.fluidInputs()),
                "the two ruby materials preserve their distinct aluminium and magnesium outlets");
        RecipeDeclaration chromium = row(rows, "chromium");
        check(chromium.itemInputs().equals(List.of(chromiumOxide, material("dust", "Carbon", 1)))
                        && chromium.itemOutputs().equals(List.of(material("dust", "Chromium", 2)))
                        && chromium.perTick() == 48,
                "all three ore families share a final steel-furnace reduction below its maximum heat input");
        for (RecipeDeclaration recipe : rows) {
            if (recipe.source().file().endsWith("RareEarthRecipes.java")
                    || recipe.source().file().endsWith("NuclearRecipes.java")
                    || recipe.source().file().endsWith("LithographyRecipes.java")
                    || recipe.source().file().endsWith("AdvancedSemiconductorRecipes.java")) {
                if (recipe.map().equals(table.name())) {
                    check((recipe.label().startsWith("rare-earth/calciothermy-")
                                    || recipe.label().equals("nuclear/thorium"))
                                    && recipe.perTick() > machine.energy().rangeMax(),
                            "only metal reductions above the steel rating share the furnace: " + recipe.label());
                }
            }
        }
    }

    private static void moduleOrderAndSourceLocations(Path repo, List<RecipeDeclaration> rows) throws IOException {
        Set<String> modules = new LinkedHashSet<>();
        Set<String> identities = new LinkedHashSet<>();
        for (RecipeDeclaration row : rows) {
            Path source = repo.resolve(row.source().file());
            check(Files.isRegularFile(source), "declaration source exists: " + row.source());
            List<String> lines = Files.readAllLines(source, StandardCharsets.UTF_8);
            check(row.source().line() > 0 && row.source().line() <= lines.size(), "source line is in bounds");
            check(lines.get(row.source().line() - 1).contains("row("), "source points at its recipe declaration");
            modules.add(source.getFileName().toString());
            check(identities.add(row.map() + "/" + row.label()), "recipe identity is unique: " + row.label());
        }
        check(List.copyOf(modules).equals(List.of("StainlessSteelRecipes.java", "WaterRecipes.java",
                "PetrochemRecipes.java", "PolymerRecipes.java", "MetallurgyRecipes.java",
                "RareEarthRecipes.java", "NuclearRecipes.java", "BaseMetalRecipes.java",
                "CircuitRecipes.java", "WaferRecipes.java", "LithographyRecipes.java",
                "PackagingRecipes.java", "AdvancedSemiconductorRecipes.java",
                "ElectrochemistryRecipes.java", "TextileRecipes.java",
                "InvestmentCastingRecipes.java", "OpticsRecipes.java", "PrecisionRecipes.java",
                "PowderManufacturingRecipes.java", "FiberOpticRecipes.java",
                "ProcessEnvironmentRecipes.java", "EngineeringMaterialRecipes.java",
                "UtilityRecipes.java", "RecordRecipes.java", "WindTurbineRecipes.java", "ExoticMetallurgyRecipes.java")),
                "all central recipe modules retain runtime registration order");
    }

    private static void rareEarthLoopExpansion(List<RecipeDeclaration> rows) {
        List<RecipeDeclaration> reductions = rows.stream()
                .filter(row -> row.label().startsWith("rare-earth/calciothermy-")).toList();
        Set<String> metals = reductions.stream().map(row -> row.itemOutputs().get(0).material())
                .collect(Collectors.toSet());
        check(reductions.size() == 11 && metals.equals(Set.of("Lanthanium", "Cerium", "Praseodymium",
                "Neodymium", "Samarium", "Europium", "Gadolinium", "Terbium", "Dysprosium",
                "Yttrium", "Lutetium")), "rare-earth helper expands all eleven elements and host spelling");
        for (RecipeDeclaration row : reductions) {
            check(row.itemInputs().get(0).count() == 2 && row.itemInputs().get(1).equals(material("dust", "Calcium", 3)),
                    "calciothermic charge retains fluoride and calcium ratio");
            check(row.itemOutputs().get(0).count() == 2
                    && row.itemOutputs().get(1).equals(material("dust", "Fluorite", 3)),
                    "calciothermy preserves the fluorite recycling output");
        }
        RecipeDeclaration cerium = row(rows, "rare-earth/fluoride-cerium");
        check(cerium.itemInputs().equals(List.of(material("dust", "CeriumOxide", 2)))
                && cerium.fluidOutputs().equals(List.of(new FluidRef("DistW", 3000), new FluidRef("Oxygen", 500))),
                "cerium's separate oxidation-state recipe is not replaced by the generic loop");
    }

    private static void rubberAndFormingExpansion(List<RecipeDeclaration> rows) {
        for (String material : List.of("StyreneButadieneRubber", "NitrileRubber")) {
            RecipeDeclaration cured = row(rows, "c8/vulcanize-raw" + material.toLowerCase(java.util.Locale.ROOT));
            check(cured.itemInputs().get(0).equals(material("dust", "Raw" + material, 1)), "helper keeps each raw rubber");
            check(cured.itemOutputs().equals(List.of(material("ingot", material, 1))), "helper emits the matching cured rubber");
        }
        RecipeDeclaration foil = row(rows, "forming/kapton/foil");
        check(foil.itemInputs().equals(List.of(material("plate", "Kapton", 1)))
                && foil.itemOutputs().equals(List.of(material("foil", "Kapton", 4))), "plate-to-foil quantity is preserved");
        RecipeDeclaration wire = row(rows, "forming/ultrahighmolecularweightpolyethylene/wire");
        check(wire.itemOutputs().equals(List.of(material("wireFine", "UltraHighMolecularWeightPolyethylene", 4))),
                "wire-enabled polymer expands its third forming route");
        check(rows.stream().noneMatch(r -> r.label().equals("forming/kapton/wire")), "foil-only polymer does not gain a wire route");
    }

    private static void keptInputsAndArrayOrdering(List<RecipeDeclaration> rows) {
        RecipeDeclaration neoprene = row(rows, "c8/vulcanize-neoprene");
        check(neoprene.keptInputs().equals(List.of(2, 3)), "neoprene preserves both oxide catalyst slots");
        check(neoprene.itemInputs().get(2).material().equals("MagnesiumOxide")
                && neoprene.itemInputs().get(3).material().equals("ZincOxide"), "kept indices still address the intended items");
        RecipeDeclaration viton = row(rows, "c11/raw-viton");
        check(viton.keptInputs().equals(List.of(0, 1)), "emulsion circuit and initiator are retained");
        check(viton.itemInputs().get(0).kind() == ItemKind.SELECTOR && viton.itemInputs().get(0).selector() == 3,
                "emulsion selector retains its circuit number");
        check(viton.itemInputs().get(1).equals(material("dustTiny", "SodiumPersulfate", 1)), "initiator retains its small prefix");
        check(viton.fluidInputs().equals(List.of(new FluidRef("GenGas_VinylideneFluoride", 600),
                new FluidRef("GenGas_Hexafluoropropylene", 400), new FluidRef("GenLiquid_DeionizedWater", 1000))),
                "water follows the monomers without changing their order or amounts");
        check(row(rows, "crack/petrol").fluidOutputs().equals(List.of(
                new FluidRef("Hydrogen", 5), new FluidRef("Methane", 15), new FluidRef("Ethylene", 30),
                new FluidRef("Propylene", 15), new FluidRef("GenGas_CFourFraction", 10),
                new FluidRef("GenLiquid_PyrolysisGasoline", 20))), "chained outputs preserve every cracking fraction");
        check(viton.duration() == 240 && viton.perTick() == 64, "helper retains duration and energy");
    }

    private static void blanketBreedingChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration irradiate = row(rows, "ssite.recipe.blanket", "nuclear/blanket-irradiate");
        check(irradiate.displayOnly()
                        && irradiate.itemInputs().equals(List.of(material("dust", "ThoriumFuelPellet", 4)))
                        && irradiate.itemOutputs().equals(List.of(material("dust", "IrradiatedThoriumBlanket", 4))),
                "the vessel's display row documents one four-pellet batch");
        RecipeDeclaration separate = row(rows, "nuclear/blanket-separate");
        check(separate.map().equals("gt.recipe.centrifuge")
                        && separate.itemInputs().equals(List.of(material("dust", "IrradiatedThoriumBlanket", 4))),
                "blanket separation runs in the centrifuge on the whole batch");
        long units = separate.itemOutputs().stream().mapToLong(i -> i.count() * weight(i.prefix())).sum();
        check(units == 4L * weight("dust"), "blanket separation balances the 288-unit batch");
        check(separate.itemOutputs().stream().anyMatch(i -> i.material().equals("Uranium233")),
                "blanket separation returns the bred uranium");
        RecipeDeclaration encapsulate = row(rows, "nuclear/fuel-u233-encapsulate");
        check(encapsulate.map().equals("gt.recipe.canner")
                        && encapsulate.itemInputs().equals(List.of(material("dustTiny", "Uranium233", 8),
                        new ItemRef(ItemKind.VANILLA, "", "", "gt6ce:reactor_rod_9201", 1, -1)))
                        && encapsulate.itemOutputs().equals(List.of(
                        new ItemRef(ItemKind.VANILLA, "", "", "gt6ce:reactor_rod_9222", 1, -1))),
                "the bred charge is encapsulated into the host U-233 fuel rod");
        check(rows.stream().noneMatch(r -> r.itemOutputs().stream().anyMatch(i ->
                        i.material().equals("Uranium233") && !i.prefix().equals("dustTiny"))),
                "no addon row manufactures a higher U-233 form than the bred tiny charge");
    }

    private static void crystalGrowth(List<RecipeDeclaration> rows) {
        var bulk = row(rows, "gt.recipe.mixer", "m9-10/nd-yag-doping");
        var small = row(rows, "gt.recipe.mixer", "m9-10/nd-yag-doping/small");
        check(bulk.itemInputs().equals(List.of(material("dust", "YttriumAluminiumGarnet", 63),
                        material("dust", "NeodymiumOxide", 1)))
                        && bulk.itemOutputs().equals(List.of(material("dust", "NeodymiumYAG", 64)))
                        && bulk.duration() == 200 && bulk.perTick() == 64, "bulk Nd:YAG mix");
        check(small.itemInputs().equals(List.of(material("dust", "YttriumAluminiumGarnet", 8),
                        material("dustTiny", "NeodymiumOxide", 1)))
                        && small.itemOutputs().equals(List.of(material("dust", "NeodymiumYAG", 8)))
                        && small.duration() == 60 && small.perTick() == 64, "starter Nd:YAG mix");

        String crucible = "gt.recipe.crystallisationcrucible";
        var argon = List.of(new FluidRef("GenGas_Argon", 1000));
        var silicon = row(rows, crucible, "m9-04/boule/silicon");
        check(silicon.itemInputs().equals(List.of(material("dust", "ElectronicGradeSilicon", 1)))
                        && silicon.fluidInputs().equals(argon)
                        && silicon.itemOutputs().equals(List.of(material("bouleGt", "Silicon", 1)))
                        && silicon.duration() == 7200 && silicon.perTick() == 16, silicon.label());
        Map.of("m9-04/boule/galliumarsenide", "GalliumArsenide",
                "m9-04/boule/indiumphosphide", "IndiumPhosphide",
                "m9-10/boule/neodymium-yag", "NeodymiumYAG").forEach((label, name) -> {
            var growth = row(rows, crucible, label);
            check(growth.itemInputs().equals(List.of(material("dust", name, 1)))
                            && growth.fluidInputs().equals(argon)
                            && growth.itemOutputs().equals(List.of(material("crystalBoule", name, 1)))
                            && growth.duration() == 4800 && growth.perTick() == 64, label);
        });
    }

    private static void opticalBlanks(List<RecipeDeclaration> rows, RecipeDeclaration module,
                                      List<RecipeDeclaration> heads) {
        String yag = "NeodymiumYAG";
        var rods = row(rows, "gt.recipe.cutter", "m9-10/cut-neodymium-yag");
        var lenses = row(rows, "gt.recipe.cutter", "m9-10/cut-neodymium-yag/lenses");
        check(rods.itemInputs().equals(List.of(material("crystalBoule", yag, 1)))
                        && rods.fluidInputs().equals(List.of(new FluidRef("GenLiquid_UltrapureWater", 1000))),
                "ultrapure water keeps the single-boule rod cut");
        check(lenses.itemInputs().equals(List.of(material("crystalBoule", yag, 2)))
                        && lenses.fluidInputs().equals(List.of(new FluidRef("GenLiquid_FilteredWater", 2000))),
                "filtered water selects the two-boule cut in one item slot");
        var parts = new ArrayList<>(heads);
        parts.add(module);
        var demand = parts.stream().flatMap(part -> part.itemInputs().stream())
                .filter(i -> i.material().equals(yag))
                .collect(Collectors.groupingBy(ItemRef::prefix, Collectors.summingInt(ItemRef::count)));
        check(demand.equals(Map.of("laserRod", 1, "opticalLens", 5)),
                "one module plus one of each head consumes one rod and five lenses");
        for (String prefix : demand.keySet()) {
            String part = prefix.equals("laserRod") ? "rod" : "lens";
            var coating = row(rows, "ssite.recipe.vacuum_coater", "m9-10/ar-coating/" + part);
            var polished = material(prefix + "Polished", yag, 1);
            check(coating.keptInputs().isEmpty() && coating.itemInputs().contains(polished)
                            && coating.itemOutputs().equals(List.of(material(prefix, yag, 1))),
                    "coating yields one finished " + part);
            for (String abrasive : List.of("alumina", "ceriumoxide")) {
                var polish = row(rows, "ssite.recipe.polisher", "m9-10/polish-" + part + "/" + abrasive);
                check(polish.keptInputs().isEmpty() && polish.itemInputs().contains(material(prefix + "Blank", yag, 1))
                                && polish.fluidInputs().equals(List.of(new FluidRef("GenLiquid_UltrapureWater", 1000)))
                                && polish.itemOutputs().equals(List.of(polished)),
                        "one blank yields one polished " + part);
            }
        }
        checkOpticalSet(rods, demand, 5, 19);
        checkOpticalSet(lenses, demand, 2, 0);
    }

    private static void checkOpticalSet(RecipeDeclaration cut, Map<String, Integer> demand,
                                        int expectedBoules, int expectedSpareRods) {
        int boules = cut.itemInputs().get(0).count();
        check(cut.keptInputs().isEmpty() && cut.outputChances().isEmpty()
                        && cut.perTick() == 64 && cut.duration() == 240 * boules,
                "deterministic blanks at the same cutting cost per boule: " + cut.label());
        int rods = cut.itemOutputs().get(0).count();
        int lenses = cut.itemOutputs().get(1).count();
        check(cut.itemOutputs().equals(List.of(material("laserRodBlank", "NeodymiumYAG", rods),
                        material("opticalLensBlank", "NeodymiumYAG", lenses))),
                "both cuts yield only rough blanks in the same slots");
        int batches = Math.max((demand.get("laserRod") + rods - 1) / rods,
                (demand.get("opticalLens") + lenses - 1) / lenses);
        check(batches * boules == expectedBoules
                        && batches * rods - demand.get("laserRod") == expectedSpareRods
                        && batches * lenses == demand.get("opticalLens"),
                "boule consumption and remaining blanks for one complete set: " + cut.label());
    }

    private static void precisionLaserChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration module = row(rows, "gt.recipe.welder", "p01/laser-module");
        check(module.itemInputs().stream().anyMatch(i -> i.prefix().equals("laserRod")
                        && i.material().equals("NeodymiumYAG"))
                        && module.itemInputs().stream().anyMatch(i -> i.prefix().equals("opticalLens")
                        && i.material().equals("NeodymiumYAG"))
                        && module.itemInputs().stream().noneMatch(i -> i.prefix().contains("Blank")
                        || i.prefix().contains("Polished")),
                "the laser module accepts only the final coated rod and lens");
        check(module.itemOutputs().equals(List.of(material("laserModule", "LaserModule", 1))),
                "the welded optical assembly yields the solid-state module");
        List<RecipeDeclaration> modes = rows.stream()
                .filter(r -> r.map().equals("ssite.recipe.precision_laser")).toList();
        check(modes.size() == 5, "the workstation delivers cutting, drilling, welding, the cooled batch row and the P-06 high-load row");
        Set<String> heads = modes.stream()
                .filter(r -> !r.keptInputs().isEmpty())
                .map(r -> r.itemInputs().get(r.keptInputs().get(0)).prefix())
                .filter(prefix -> prefix.endsWith("Head"))
                .collect(Collectors.toSet());
        check(heads.equals(Set.of("laserCuttingHead", "laserDrillingHead", "laserWeldingHead")),
                "each basic mode keeps its own head and cannot match another mode");
        List<RecipeDeclaration> headRows = rows.stream().filter(r -> r.map().equals("gt.recipe.welder")
                && r.label().startsWith("p01/head/")).toList();
        check(headRows.size() == 3 && headRows.stream().allMatch(r -> r.itemOutputs().size() == 1
                        && r.itemOutputs().get(0).count() == 1
                        && r.itemInputs().stream().anyMatch(i -> i.kind() == ItemKind.SELECTOR))
                        && headRows.stream().map(r -> r.itemOutputs().get(0).prefix()).collect(Collectors.toSet()).equals(heads)
                        && headRows.stream().map(r -> r.itemInputs().stream()
                        .filter(i -> i.kind() == ItemKind.SELECTOR).findFirst().orElseThrow().selector())
                        .distinct().count() == 3,
                "every head has a welding source and a distinct selector keeps the rows apart");
        opticalBlanks(rows, module, headRows);
        check(modes.stream().allMatch(r -> r.fluidInputs().size() == 1
                        && r.fluidInputs().get(0).field().equals("GenGas_Argon")),
                "every mode uses an argon medium");
        check(modes.stream().filter(r -> !r.label().equals("p06/high-load-drill"))
                        .allMatch(r -> r.keptInputs().size() == 1),
                "every basic mode keeps one tool");
        check(modes.stream().filter(r -> r.itemOutputs().get(0).count() == 3).allMatch(r ->
                        r.itemInputs().get(r.keptInputs().get(0)).prefix().equals("coolingAssembly")),
                "the cooled row batches three nozzles with a kept cooling assembly");
        check(modes.stream().allMatch(r -> r.itemInputs().stream()
                        .filter(i -> !i.prefix().endsWith("Head") && !i.prefix().equals("coolingAssembly")
                                && !i.prefix().equals("ablativeBacking"))
                        .allMatch(i -> i.prefix().equals("plate") && i.material().equals("StainlessSteel316L"))),
                "the first batch uses one alloy already supplied by AOD");
        RecipeDeclaration highLoad = row(rows, "ssite.recipe.precision_laser", "p06/high-load-drill");
        check(highLoad.itemInputs().equals(List.of(
                        material("plate", "StainlessSteel316L", 6),
                        material("ablativeBacking", "AblativeComposite", 1)))
                        && highLoad.keptInputs().isEmpty()
                        && highLoad.itemOutputs().equals(List.of(
                        material("precisionNozzle", "StainlessSteel316L", 6),
                        material("ablativeBackingSpent", "AblativeComposite", 1)))
                        && highLoad.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 6000))),
                "the P-06 high-load row consumes one backing and returns one spent backing");
        check(highLoad.duration() == 6 * row(rows, "p01/drill-nozzle").duration()
                        && highLoad.perTick() == row(rows, "p01/drill-nozzle").perTick(),
                "the high-load batch keeps the single-piece material and energy rate");
    }

    private static void powderManufacturingChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration mill = row(rows, "p05/powder-mill");
        check(mill.itemInputs().equals(List.of(material("dust", "StainlessSteel316L", 1)))
                        && mill.itemOutputs().equals(List.of(material("rawPowder", "StainlessSteel316L", 1))),
                "ordinary powder is only milled into raw powder");
        RecipeDeclaration classify = row(rows, "p05/classify");
        check(classify.itemInputs().equals(List.of(material("rawPowder", "StainlessSteel316L", 2)))
                        && classify.itemOutputs().equals(List.of(
                        material("classifiedPowder", "StainlessSteel316L", 1),
                        material("screenTailings", "StainlessSteel316L", 1))),
                "classification splits the milled charge into qualified powder and tailings");
        RecipeDeclaration print = row(rows, "ssite.recipe.powder_bed", "p05/print");
        check(print.displayOnly()
                        && print.itemInputs().equals(List.of(
                        material("classifiedPowder", "StainlessSteel316L", 4),
                        material("controlModule", "PrecisionControlModule", 1),
                        material("coolingAssembly", "StainlessSteel316L", 1)))
                        && print.keptInputs().equals(List.of(1, 2))
                        && print.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 4000)))
                        && print.itemOutputs().equals(List.of(
                        material("printedBlank", "StainlessSteel316L", 1),
                        material("reclaimPowder", "StainlessSteel316L", 2))),
                "the powder-bed display fixes powder, module, cooling, gas and both outputs");
        RecipeDeclaration desupport = row(rows, "p05/desupport");
        check(desupport.itemInputs().equals(List.of(material("printedBlank", "StainlessSteel316L", 1)))
                        && desupport.itemOutputs().equals(List.of(
                        material("desupportedBlank", "StainlessSteel316L", 1),
                        material("printedSupport", "StainlessSteel316L", 2))),
                "support removal forces the independent blank id");
        RecipeDeclaration heat = row(rows, "p05/heat-treat");
        check(heat.itemInputs().equals(List.of(
                        material("desupportedBlank", "StainlessSteel316L", 1),
                        material("carbonCarbonSetter", "CarbonCarbon", 1)))
                        && heat.keptInputs().equals(List.of(1))
                        && heat.itemOutputs().equals(List.of(
                        material("coolingBlock", "StainlessSteel316L", 1))),
                "heat treatment accepts only the desupported blank and retains the P-06 kiln setter");
        check(rows.stream().noneMatch(r -> r.itemInputs().stream()
                        .anyMatch(i -> i.prefix().equals("printedBlank"))
                        && r.itemOutputs().stream().anyMatch(i -> i.prefix().equals("coolingBlock"))),
                "a printed blank cannot skip desupport and heat treatment");
        for (String label : List.of("p05/reclaim-classify", "p05/tailings-recycle", "p05/support-recycle")) {
            RecipeDeclaration recycle = row(rows, label);
            long in = recycle.itemInputs().stream().mapToLong(ItemRef::count).sum();
            long out = recycle.itemOutputs().stream().mapToLong(ItemRef::count).sum();
            check(out <= in, "recycling row " + label + " cannot create material");
        }
        check(row(rows, "p05/reclaim-classify").itemOutputs().get(0).count()
                        < row(rows, "p05/reclaim-classify").itemInputs().get(0).count(),
                "reclaim reclassification returns less qualified powder than it consumes");
        List<String> unexpectedPowderForms = rows.stream().filter(r -> r.label().startsWith("p05/")
                        && !r.map().equals("ssite.recipe.precision_laser"))
                .flatMap(r -> r.itemInputs().stream())
                .filter(i -> i.material().equals("StainlessSteel316L"))
                .filter(i -> !Set.of("dust", "rawPowder", "classifiedPowder", "reclaimPowder",
                        "screenTailings", "printedBlank", "desupportedBlank", "printedSupport",
                        "coolingBlock", "coolingAssembly", "precisionNozzle").contains(i.prefix()))
                .map(i -> i.prefix() + ":" + i.material())
                .toList();
        check(unexpectedPowderForms.isEmpty(),
                "the powder route only uses the whitelisted alloy and its own forms; unexpected "
                        + unexpectedPowderForms);
    }

    private static void fiberOpticChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration frit = row(rows, "gt.recipe.mixer", "p02/optical-glass-frit");
        check(frit.itemInputs().equals(List.of(material("dust", "SiliconDioxide", 8),
                        material("dust", "GermaniumDioxide", 2)))
                        && frit.itemOutputs().equals(List.of(material("dust", "OpticalGlassFrit", 10))),
                "the glass batch conserves eight silica and two germania units");
        RecipeDeclaration preform = row(rows, "ssite.recipe.melting_furnace", "p02/preform");
        check(preform.itemInputs().equals(List.of(material("dust", "OpticalGlassFrit", 10)))
                        && preform.itemOutputs().equals(List.of(material("fiberPreform", "OpticalFiber", 1))),
                "one preform carries the full ten-unit batch");
        RecipeDeclaration draw = row(rows, "ssite.recipe.fiber_drawing", "p02/draw-fiber");
        check(draw.itemInputs().equals(List.of(material("fiberPreform", "OpticalFiber", 1),
                        material("precisionNozzle", "StainlessSteel316L", 1)))
                        && draw.keptInputs().equals(List.of(1)),
                "the drawing row keeps the P-01 nozzle instead of consuming it");
        check(draw.itemOutputs().equals(List.of(material("bareFiber", "OpticalFiber", 8),
                        material("dust", "OpticalGlassScrap", 2))),
                "drawing reports eighty percent fiber and twenty percent scrap");
        check(draw.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 1000))),
                "drawing uses an argon medium");
        RecipeDeclaration coat = row(rows, "ssite.recipe.fiber_drawing", "p02/coat-fiber");
        check(coat.itemInputs().equals(List.of(material("bareFiber", "OpticalFiber", 8),
                        material("ingot", "SiliconeRubber", 1)))
                        && coat.itemOutputs().equals(List.of(material("coatedFiber", "OpticalFiber", 8))),
                "coating consumes the existing silicone rubber");
        RecipeDeclaration spool = row(rows, "ssite.recipe.fiber_drawing", "p02/spool-fiber");
        check(spool.itemInputs().equals(List.of(material("coatedFiber", "OpticalFiber", 8),
                        material("plate", "StainlessSteel316L", 1)))
                        && spool.itemOutputs().equals(List.of(material("fiberSpool", "OpticalFiber", 1))),
                "spooling keeps the eight-unit glass core");
        RecipeDeclaration scrap = row(rows, "ssite.recipe.melting_furnace", "p02/scrap-recovery");
        check(scrap.itemInputs().equals(List.of(material("dust", "OpticalGlassScrap", 2)))
                        && scrap.itemOutputs().equals(List.of(material("dust", "OpticalGlassFrit", 1))),
                "scrap recovery returns half a unit and cannot multiply germanium");
        List<RecipeDeclaration> drawing = rows.stream()
                .filter(r -> r.map().equals("ssite.recipe.fiber_drawing")).toList();
        check(drawing.size() == 3 && drawing.stream().allMatch(r -> r.itemInputs().size() == 2),
                "the drawing table holds the three two-input fiber steps");
    }

    private static void advancedSemiconductorChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration clean = row(rows, "p03/clean");
        check(clean.itemInputs().equals(List.of(material("wafer", "Silicon", 1)))
                        && clean.fluidInputs().equals(List.of(new FluidRef("GenGas_Ozone", 1000)))
                        && clean.itemOutputs().equals(List.of(material("advancedWafer", "AdvancedCleanedWafer", 1))),
                "advanced lithography starts from raw silicon and a distinct ozone clean");
        check(rows.stream().noneMatch(r -> r.label().startsWith("p03/")
                        && r.itemInputs().stream().anyMatch(i -> i.material().equals("ProcessedWafer"))),
                "the old processed wafer has no route into the advanced chain");

        RecipeDeclaration implant = row(rows, "ssite.recipe.ion_implanter", "p03/implant");
        check(implant.displayOnly()
                        && implant.itemInputs().equals(List.of(material("advancedWafer", "AdvancedStrippedWafer", 1),
                        material("dust", "Phosphorus", 1)))
                        && implant.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 1000)))
                        && implant.itemOutputs().equals(List.of(material("advancedWafer", "ImplantedWafer", 1))),
                "the implanter display row documents the wafer, phosphorus and argon charge");

        RecipeDeclaration anneal = row(rows, "p03/anneal");
        check(anneal.itemInputs().equals(List.of(material("advancedWafer", "ImplantedWafer", 1)))
                        && anneal.itemOutputs().equals(List.of(material("advancedWafer", "AnnealedWafer", 1))),
                "only the implanted state can be annealed");

        RecipeDeclaration dice = row(rows, "p03/dice");
        check(dice.itemInputs().equals(List.of(material("advancedWafer", "AdvancedProcessedWafer", 1)))
                        && dice.itemOutputs().equals(List.of(material("advancedDie", "AdvancedChipDie", 8))),
                "advanced dice consumes only the processed advanced wafer");

        RecipeDeclaration module = row(rows, "p03/control-module");
        check(module.itemOutputs().equals(List.of(material("controlModule", "PrecisionControlModule", 1)))
                        && module.itemInputs().stream().anyMatch(i -> i.kind() == ItemKind.VANILLA
                        && i.itemId().equals("gt6ce:circuit_elite"))
                        && module.itemInputs().stream().anyMatch(i -> i.prefix().equals("ceramicClamp")
                        && i.material().equals("EngineeringCeramic"))
                        && module.itemInputs().stream().noneMatch(i -> i.prefix().equals("precisionFixture"))
                        && module.itemInputs().stream().noneMatch(i -> i.prefix().equals("advancedWafer")
                        || i.prefix().equals("advancedDie")),
                "the control module consumes the P-06 ceramic clamp plus existing Elite and P-01 parts");

        RecipeDeclaration template = row(rows, "p03/program-template");
        check(template.itemOutputs().equals(List.of(material("programTemplate", "ProgramTemplate", 1))),
                "the program template has an explicit manufacturing row");

        RecipeDeclaration ebeam = row(rows, "ssite.recipe.electron_beam", "p03/ebeam");
        check(ebeam.displayOnly() && ebeam.keptInputs().equals(List.of(1))
                        && ebeam.itemOutputs().equals(List.of(material("advancedWafer", "EBeamExposedWafer", 1))),
                "the electron-beam display row keeps the template and shares the later route");
    }

    private static long weight(String prefix) {
        return switch (prefix) {
            case "dust" -> 72;
            case "dustTiny" -> 8;
            case "dustDiv72" -> 1;
            default -> throw new AssertionError("unexpected dust prefix: " + prefix);
        };
    }

    private static void displayRowsRemainSeparate(List<RecipeDeclaration> rows) throws Exception {
        Map<String, Long> counts = rows.stream().filter(RecipeDeclaration::displayOnly)
                .collect(Collectors.groupingBy(RecipeDeclaration::map, Collectors.counting()));
        check(counts.equals(Map.ofEntries(
                        Map.entry("ssite.recipe.aod", 3L), Map.entry("ssite.recipe.large_aod", 3L),
                        Map.entry("ssite.recipe.var", 5L), Map.entry("ssite.recipe.blanket", 1L),
                        Map.entry("ssite.recipe.ion_implanter", 1L), Map.entry("ssite.recipe.electron_beam", 1L),
                        Map.entry("ssite.recipe.powder_bed", 1L), Map.entry("ssite.recipe.gasifier", 2L),
                        Map.entry("ssite.recipe.record_lathe", 1L), Map.entry("gt.recipe.electrolyzer", 1L),
                        Map.entry("gt.recipe.press", 1L), Map.entry("gt.recipe.laserengraver", 1L),
                        Map.entry("ssite.recipe.molten_salt_reactor", 2L),
                        Map.entry("ssite.recipe.large_process_reactor", 3L),
                        Map.entry("ssite.recipe.large_process_reactor_luv", 6L),
                        Map.entry("ssite.recipe.large_process_reactor_zpm", 10L),
                        Map.entry("ssite.recipe.large_process_reactor_uv", 13L))),
                "behavior groups and all four track-bearing manufacturing maps retain their exact display-row counts");
        List<RecipeDeclaration> records = rows.stream()
                .filter(r -> r.trackSource() != null).toList();
        check(records.size() == 4 && records.stream().collect(Collectors.toMap(
                        RecipeDeclaration::label, RecipeDeclaration::map)).equals(Map.of(
                        "m8-01/cut-master", "ssite.recipe.record_lathe",
                        "m8-01/nickel-stamper", "gt.recipe.electrolyzer",
                        "m8-01/press-vinyl", "gt.recipe.press",
                        "m8-02/record-cdr", "gt.recipe.laserengraver")),
                "record mastering, electroforming, pressing and CD recording remain the four exact display stages");
        RecipeDeclaration master = row(records, "m8-01/cut-master");
        for (int invalid : List.of(-1, 0, master.itemInputs().size())) {
            expectFailure(() -> new RecipeDeclaration(master.map(), master.label(), master.itemInputs(),
                    master.itemOutputs(), List.of(), List.of(), master.duration(), master.perTick(),
                    List.of(), master.keptInputs(), true, List.of(), master.source(), invalid),
                    "track sources must address an actual carrier input");
        }
        List<MaterialReport.MaterialRow> recordEvidence = MaterialReport.analyze(List.of(), records);
        for (String id : List.of("ssite:vinyl_record", "ssite:cd_record")) {
            MaterialReport.MaterialRow record = materialRow(recordEvidence, id);
            check(record.producers().size() == 1 && record.producers().get(0).category().equals("display"),
                    "a dynamic record output retains display evidence instead of claiming a static recipe: " + id);
        }
        MaterialReport.MaterialRow template = materialRow(recordEvidence, "TrackOne");
        check(template.uses().size() == 2 && template.uses().stream().allMatch(e -> e.category().equals("display"))
                        && !MaterialReport.hasConsumption(template),
                "the reusable template is shown in both dynamic routes without claiming ordinary consumption");
        RecipeDeclaration var = row(rows, "var/ta4hfc5");
        check(var.itemOutputs().equals(List.of(material("dust", "TantalumHafniumCarbide", 10)))
                && var.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 200))), "VAR display retains alloy and argon quantities");
        RecipeDeclaration small = row(rows, "ssite.recipe.aod", "argon");
        RecipeDeclaration large = row(rows, "ssite.recipe.large_aod", "argon");
        check(small.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 10)))
                && large.fluidInputs().equals(List.of(new FluidRef("Oxygen", 10), new FluidRef("GenGas_Argon", 10))),
                "small and large AOD do not share the wrong gas inputs");
    }

    private static void registryConditions(List<RecipeDeclaration> rows) {
        var ethanol = List.of(new DistinctFluids("GenLiquid_Ethanol", "BioEthanol"));
        var grape = List.of(new DistinctFluids("Vinegar_Grape", "Vinegar_Apple"));
        var conditional = rows.stream().filter(r -> !r.distinctFluids().isEmpty())
                .collect(Collectors.toMap(RecipeDeclaration::label, RecipeDeclaration::distinctFluids));
        check(conditional.equals(Map.of("c4/ethanol-dehydro-pure", ethanol,
                        "c4/ethanol-condense-pure", ethanol, "c3/pva-pure", ethanol,
                        "cellulose-acetate/Wood", grape, "cellulose-acetate/Paper", grape,
                        "c1/acetic-acid-vinegar_grape", grape)),
                "optional ethanol and grape-vinegar routes retain their runtime identity guards");
        for (String label : List.of("c4/ethanol-dehydro", "c4/ethanol-condense", "c3/pva"))
            check(row(rows, label).distinctFluids().isEmpty(), "ordinary ethanol routes remain unconditional");
        for (String pulp : List.of("Wood", "Paper")) {
            RecipeDeclaration apple = row(rows, "cellulose-acetate/apple/" + pulp);
            check(apple.distinctFluids().isEmpty()
                            && apple.itemOutputs().equals(row(rows, "cellulose-acetate/" + pulp).itemOutputs()),
                    "apple vinegar keeps cellulose acetate available when grape vinegar is missing");
        }
    }

    private static void vanillaItems(List<RecipeDeclaration> rows) {
        RecipeDeclaration sponge = row(rows, "c7/sponge");
        check(sponge.itemInputs().equals(List.of(new ItemRef(ItemKind.VANILLA, "", "", "minecraft:yellow_dye", 1, -1))),
                "vanilla dye remains a concrete item rather than an inferred material");
        check(sponge.itemOutputs().equals(List.of(new ItemRef(ItemKind.VANILLA, "", "", "minecraft:sponge", 1, -1))),
                "vanilla sponge output survives symbolic declaration");
    }

    private static void chancesAndFuelQuantities(List<RecipeDeclaration> rows) {
        RecipeDeclaration copper = row(rows, "m7/copper-electrorefine");
        check(copper.outputChances().equals(List.of(10000, 10000, 2500)), "electrorefining chance slots retain their order");
        check(copper.itemOutputs().equals(List.of(material("dust", "Copper", 2), material("dust", "CopperAnodeSlime", 1),
                material("dust", "PlatinumGroupConcentrate", 1))), "rare byproduct stays in the probabilistic slot");
        RecipeDeclaration pentane = row(rows, "fuel/pentane");
        check(pentane.itemOutputs().isEmpty() && pentane.perTick() == -48 && pentane.duration() == 7,
                "fuel declaration retains generation sign and duration without item products");
        check(pentane.fluidInputs().equals(List.of(new FluidRef("GenLiquid_Pentane", 1)))
                && pentane.fluidOutputs().equals(List.of(new FluidRef("CarbonDioxide", 1))), "fuel fluid units remain unchanged");
    }

    private static void immutableDeclarations(List<RecipeDeclaration> rows) throws Exception {
        expectUnsupported(() -> rows.clear(), "declaration list is immutable");
        RecipeDeclaration viton = row(rows, "c11/raw-viton");
        expectUnsupported(() -> viton.itemInputs().clear(), "item inputs are immutable");
        expectUnsupported(() -> viton.itemOutputs().clear(), "item outputs are immutable");
        expectUnsupported(() -> viton.fluidInputs().clear(), "fluid inputs are immutable");
        expectUnsupported(() -> viton.fluidOutputs().clear(), "fluid outputs are immutable");
        expectUnsupported(() -> viton.keptInputs().clear(), "kept slot metadata is immutable");
        expectUnsupported(() -> row(rows, "m7/copper-electrorefine").outputChances().clear(), "chances are immutable");
        expectUnsupported(() -> row(rows, "c3/pva-pure").distinctFluids().clear(), "conditions are immutable");
        List<ItemRef> mutable = new ArrayList<>(List.of(material("dust", "Carbon", 1)));
        RecipeDeclaration snapshot = fixture("copy", mutable, List.of(), List.of(), List.of(), List.of(), false, List.of());
        mutable.clear();
        check(snapshot.itemInputs().size() == 1, "caller-owned lists are defensively copied");
    }

    private static void repeatableDeclarations(List<RecipeDeclaration> rows) {
        check(rows.equals(ChemistryRecipes.declarations()), "repeated execution neither accumulates rows nor changes order or sources");
    }

    private static void formingAndCatalystEvidence(List<RecipeDeclaration> rows) {
        RecipeDeclaration forming = row(rows, "forming/polypropylene/plate");
        RecipeDeclaration curing = row(rows, "c8/vulcanize-rawstyrenebutadienerubber");
        List<MaterialReport.MaterialRow> analyzed = MaterialReport.analyze(List.of(
                MaterialDeclaration.builder("Polypropylene").dust().polymer().build()), List.of(forming, curing));
        MaterialReport.MaterialRow polymer = materialRow(analyzed, "Polypropylene");
        check(!polymer.uses().isEmpty() && polymer.uses().stream().allMatch(e -> e.category().equals("forming")),
                "forming does not make a polymer appear to have a process consumption route");
        check(!MaterialReport.hasConsumption(polymer), "a forming-only material remains in the review list");
        MaterialReport.MaterialRow zinc = materialRow(analyzed, "ZincOxide");
        check(!zinc.uses().isEmpty() && zinc.uses().stream().allMatch(e -> e.category().equals("catalyst")),
                "kept zinc oxide is reported as reusable tooling, not ongoing consumption");
        check(!MaterialReport.hasConsumption(zinc), "reusable catalyst is not reported as ongoing consumption");
        check(materialRow(analyzed, "RawStyreneButadieneRubber").uses().stream().anyMatch(e -> e.category().equals("process")),
                "the same curing recipe still consumes its rubber substrate");
    }

    private static void recyclingAndConditionalEvidence(List<RecipeDeclaration> rows) {
        RecipeDeclaration copper = row(rows, "m7/copper-electrorefine");
        check(MaterialReport.classify(copper, 0, true).equals("recycle"), "950 mB returned acid is classified as recycling");
        check(MaterialReport.classify(copper, 0, false).equals("process"), "acid recycling does not hide copper consumption");
        RecipeDeclaration conditional = row(rows, "c3/pva-pure");
        List<MaterialReport.MaterialRow> analyzed = MaterialReport.analyze(List.of(), List.of(conditional));
        MaterialReport.MaterialRow acetate = materialRow(analyzed, "PolyvinylAcetate");
        check(!acetate.uses().isEmpty() && acetate.uses().stream().allMatch(MaterialReport.Evidence::conditional),
                "registry-dependent consumption retains conditional evidence");
        check(!MaterialReport.hasConsumption(acetate), "conditional-only evidence cannot claim an unconditional sink");
    }

    private static void fuelAndDisplayEvidence(List<RecipeDeclaration> rows) {
        RecipeDeclaration fuel = row(rows, "fuel/pentane");
        RecipeDeclaration display = row(rows, "var/titanium");
        check(MaterialReport.classify(fuel, 0, true).equals("fuel"), "a recipe without item products can be a fuel sink");
        List<MaterialReport.MaterialRow> analyzed = MaterialReport.analyze(List.of(), List.of(display));
        MaterialReport.MaterialRow sponge = materialRow(analyzed, "TitaniumSponge");
        check(!sponge.uses().isEmpty() && sponge.uses().stream().allMatch(e -> e.category().equals("display")),
                "a behavior display remains visible without becoming an executable process recipe");
        check(!MaterialReport.hasConsumption(sponge), "display-only evidence does not pretend to be a normal recipe registration");
    }

    private static void thoriumFuelChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration compact = row(rows, "nuclear/fuel-thorium-compact");
        check(compact.map().equals("gt.recipe.press")
                && compact.itemInputs().equals(List.of(material("dust", "ThoriumDioxide", 1),
                        material("dustTiny", "Graphite", 1)))
                && compact.itemOutputs().equals(List.of(material("dust", "ThoriumFuelCompact", 1))),
                "thorium fuel pressing keeps the oxide and the green compact as distinct items");
        RecipeDeclaration sinter = row(rows, "nuclear/fuel-thorium-sinter");
        check(sinter.map().equals("ssite.recipe.heat_treatment_furnace")
                && sinter.itemInputs().equals(List.of(material("dust", "ThoriumFuelCompact", 1)))
                && sinter.itemOutputs().equals(List.of(material("dust", "ThoriumFuelPellet", 1)))
                && sinter.fluidInputs().equals(List.of(new FluidRef("GenGas_Argon", 1000))),
                "thorium fuel sintering consumes the compact under argon");
        RecipeDeclaration encapsulate = row(rows, "nuclear/fuel-thorium-encapsulate");
        check(encapsulate.map().equals("gt.recipe.canner")
                && encapsulate.itemInputs().equals(List.of(
                        material("dust", "ThoriumFuelPellet", 1),
                        new ItemRef(ItemKind.VANILLA, "", "", "gt6ce:reactor_rod_9201", 1, -1)))
                && encapsulate.itemOutputs().equals(List.of(
                        new ItemRef(ItemKind.VANILLA, "", "", "gt6ce:fuel_rod_th_232", 1, -1)))
                && encapsulate.duration() == 16 && encapsulate.perTick() == 16,
                "the sintered pellet enters the host thorium rod through the canner");
    }

    private static void spentFuelChain(List<RecipeDeclaration> rows) {
        RecipeDeclaration disassemble = row(rows, "nuclear/spent-disassemble");
        check(disassemble.map().equals("gt.recipe.shredder")
                && disassemble.itemInputs().equals(List.of(
                        new ItemRef(ItemKind.VANILLA, "", "", "gt6ce:reactor_rod_9310", 1, -1)))
                && disassemble.itemOutputs().equals(List.of(
                        material("scrapGt", "Zirconium", 9), material("dust", "SpentThoriumFuel", 1)))
                && disassemble.fluidInputs().isEmpty() && disassemble.fluidOutputs().isEmpty(),
                "disassembly accepts only the independent depleted rod item and a fuel-free shredder row");
        RecipeDeclaration separate = row(rows, "nuclear/spent-separate");
        check(separate.map().equals("gt.recipe.centrifuge")
                && separate.itemInputs().equals(List.of(material("dust", "SpentThoriumFuel", 1)))
                && separate.itemOutputs().equals(List.of(
                        material("dustTiny", "Thorium", 1), material("dustDiv72", "Uranium", 6),
                        material("dustDiv72", "FissionProductResidue", 58)))
                && separate.fluidInputs().isEmpty(),
                "separation consumes one spent batch and returns the host thorium and uranium units");
        check(separate.itemOutputs().get(0).count() * 8
                + separate.itemOutputs().get(1).count()
                + separate.itemOutputs().get(2).count() == 72,
                "separation balances the 72-unit dust batch without creating nuclear material");
        RecipeDeclaration solidify = row(rows, "nuclear/spent-solidify");
        check(solidify.map().equals("ssite.recipe.melting_furnace")
                && solidify.itemInputs().equals(List.of(
                        material("dustDiv72", "FissionProductResidue", 58),
                        material("dust", "Glass", 3), material("dust", "Borax", 1)))
                && solidify.itemOutputs().equals(List.of(material("dust", "SolidifiedFissionResidue", 1))),
                "solidification consumes the residue with the glass matrix and emits a separate storage item");
        check(rows.stream().noneMatch(r -> !r.label().startsWith("nuclear/spent-")
                        && !r.label().startsWith("nuclear/blanket-")
                        && (r.itemInputs().stream().anyMatch(i -> i.material().equals("SpentThoriumFuel")
                                || i.material().equals("FissionProductResidue"))
                        || r.itemOutputs().stream().anyMatch(i -> i.material().equals("FissionProductResidue")))),
                "spent batches and residues have no route outside the spent-fuel and blanket groups");
        check(rows.stream().noneMatch(r -> r.itemOutputs().stream().anyMatch(i ->
                        i.kind() == ItemKind.VANILLA && i.itemId().equals("gt6ce:reactor_rod_9310"))),
                "no addon recipe manufactures a depleted rod");
    }

    private static void craftingInputsAndRemovalRules() throws Exception {
        withTemporaryDirectory(temp -> {
            Files.writeString(temp.resolve("part.json"), """
                    {"type":"minecraft:crafting_shaped","pattern":["ABA"," A "],
                     "key":{"A":{"item":"ssite:plate_fixture"},"B":{"tag":"forge:rods/fixture"}},
                     "result":{"item":"ssite:fixture_part","count":2}}
                    """, StandardCharsets.UTF_8);
            Files.writeString(temp.resolve("removed.json"), """
                    {"type":"gt6ce:machine_removal","map":"gt.recipe.mixer",
                     "item_inputs":[{"item":"ssite:plate_fixture"}],
                     "item_outputs":[{"item":"ssite:removed_output"}]}
                    """, StandardCharsets.UTF_8);
            List<String> diagnostics = new ArrayList<>();
            List<MaterialReport.CraftingRecipe> recipes = MaterialReport.readCrafting(temp, diagnostics);
            check(recipes.size() == 1, "removal predicates never become crafting consumption");
            MaterialReport.CraftingRecipe crafting = recipes.get(0);
            check(crafting.output().equals("ssite:fixture_part") && crafting.count() == 2, "crafting output quantity is retained");
            check(crafting.inputs().stream().anyMatch(i -> i.alternatives().equals(List.of("ssite:plate_fixture")) && i.count() == 3),
                    "shaped ingredient count comes from repeated pattern cells, not the key size");
            check(crafting.inputs().stream().anyMatch(i -> i.alternatives().equals(List.of("#forge:rods/fixture")) && i.count() == 1),
                    "ingredient tags stay unresolved alternatives");
        });
    }

    private static void shapelessAlternativesAndUnsupportedTypes() throws Exception {
        withTemporaryDirectory(temp -> {
            Files.writeString(temp.resolve("mixed.json"), """
                    {"type":"minecraft:crafting_shapeless",
                     "ingredients":[[{"item":"ssite:resin_a"},{"tag":"forge:resins"}],{"item":"ssite:fiber"}],
                     "result":{"id":"ssite:laminate","count":3}}
                    """, StandardCharsets.UTF_8);
            Files.writeString(temp.resolve("unknown.json"), """
                    {"type":"example:future_processing","ingredient":{"item":"ssite:fiber"},"result":"ssite:unknown"}
                    """, StandardCharsets.UTF_8);
            List<String> diagnostics = new ArrayList<>();
            List<MaterialReport.CraftingRecipe> recipes = MaterialReport.readCrafting(temp, diagnostics);
            check(recipes.size() == 1, "unsupported serializers do not masquerade as parsed crafting recipes");
            MaterialReport.CraftingRecipe recipe = recipes.get(0);
            check(recipe.output().equals("ssite:laminate") && recipe.count() == 3, "NeoForge-style result id retains its quantity");
            check(recipe.inputs().size() == 2 && recipe.inputs().get(0).count() == 1
                    && Set.copyOf(recipe.inputs().get(0).alternatives()).equals(Set.of("ssite:resin_a", "#forge:resins")),
                    "alternative ingredients remain one choice rather than two mandatory inputs");
            check(diagnostics.stream().anyMatch(d -> d.contains("example:future_processing")), "unknown recipe type has an explicit coverage diagnostic");
        });
    }

    private static void processedRecipesMatchSources(Path repo, String loader) throws IOException {
        check(loader.equals("forge") || loader.equals("neoforge"), "unknown recipe loader: " + loader);
        boolean modern = loader.equals("neoforge");
        String resourceRoot = "/data/ssite/";
        String expectedDirectory = modern ? "recipe/" : "recipes/";
        String otherDirectory = modern ? "recipes/" : "recipe/";
        Path sources = repo.resolve("common/src/main/resources/data/ssite/recipes");
        try (var files = Files.walk(sources)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".json")).sorted().toList()) {
                String relative = sources.relativize(file).toString().replace('\\', '/');
                String resource = resourceRoot + expectedDirectory + relative;
                String otherResource = resourceRoot + otherDirectory + relative;
                check(MaterialReportTests.class.getResource(otherResource) == null,
                        "recipe copied to the wrong directory on " + loader + ": " + otherResource);

                JsonObject expected = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                if (relative.equals("remove_roaster_galena.json")) {
                    check(expected.has("item_outputs") && expected.getAsJsonArray("item_outputs").get(0)
                                    .getAsJsonObject().get("tag").getAsString().equals("gt6ce:material/lead"),
                            "galena removal must preserve the roaster batch producing lead calcine");
                }
                String type = expected.get("type").getAsString();
                if (modern && (type.equals("minecraft:crafting_shaped") || type.equals("minecraft:crafting_shapeless"))) {
                    JsonObject result = expected.getAsJsonObject("result");
                    if (result.has("item")) result.add("id", result.remove("item"));
                    if (!result.has("count")) result.addProperty("count", 1);
                }

                try (var input = MaterialReportTests.class.getResourceAsStream(resource)) {
                    check(input != null, "missing processed recipe on " + loader + ": " + resource);
                    String json = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                    checkUniqueRecipeResultKeys(json, resource);
                    check(expected.equals(JsonParser.parseString(json)),
                            "processed recipe differs from expected JSON on " + loader + ": " + resource);
                }
            }
        }
    }

    private static void checkUniqueRecipeResultKeys(String json, String resource) throws IOException {
        try (var reader = new JsonReader(new StringReader(json))) {
            boolean seenResult = false;
            reader.beginObject();
            while (reader.hasNext()) {
                if (!reader.nextName().equals("result")) {
                    reader.skipValue();
                    continue;
                }
                check(!seenResult, "duplicate result in " + resource);
                seenResult = true;
                if (reader.peek() != JsonToken.BEGIN_OBJECT) {
                    reader.skipValue();
                    continue;
                }
                Set<String> keys = new LinkedHashSet<>();
                reader.beginObject();
                while (reader.hasNext()) {
                    String key = reader.nextName();
                    check(keys.add(key), "duplicate result key '" + key + "' in " + resource);
                    reader.skipValue();
                }
                reader.endObject();
            }
            reader.endObject();
        }
    }

    private static void optionalNotesAndUnknownTargets() throws Exception {
        withTemporaryDirectory(temp -> {
            List<String> diagnostics = new ArrayList<>();
            Path notes = temp.resolve("notes.json");
            check(MaterialReport.readIntents(notes, Set.of("Polypropylene"), diagnostics).isEmpty(), "missing local notes do not block a report");
            Files.writeString(notes, """
                    {"version":1,"groups":[{"materials":["Polypropylene","MissingFutureMaterial"],
                     "stage":"M9","component":"fixture","destination":"external fixture",
                     "status":"external","source":"docs/inspiration.md"}]}
                    """, StandardCharsets.UTF_8);
            List<MaterialReport.Intent> intents = MaterialReport.readIntents(notes, Set.of("Polypropylene"), diagnostics);
            check(intents.size() == 2 && intents.stream().anyMatch(i -> i.material().equals("MissingFutureMaterial")),
                    "unknown planned targets stay visible rather than disappearing");
            check(diagnostics.stream().anyMatch(d -> d.contains("MissingFutureMaterial")), "unknown target has an explicit diagnostic");
            check(intents.stream().allMatch(i -> i.status().equals("external")), "external scope does not become an implemented use");
        });
    }

    private static void processMachineResources(Path repo, MaterialReport.Catalog catalog) throws IOException {
        Path assets = repo.resolve("common/src/main/resources/assets/ssite");
        var english = MaterialReport.readObject(assets.resolve("lang/en_us.json"));
        var chinese = MaterialReport.readObject(assets.resolve("lang/zh_cn.json"));
        Set<String> textures = new LinkedHashSet<>();
        for (var family : ProcessMachines.values()) {
            check(english.has(family.map()) && chinese.has(family.map()), "table names for " + family);
            String front = "ssite:block/machine/process/overlay/" + family.map().substring("ssite.recipe.".length());
            var table = family.table();
            Set<String> ports = new LinkedHashSet<>(List.of("north", "down"));
            if (table.inputItems() > 0) ports.add("up");
            if (table.outputItems() > 0) ports.add("south");
            if (table.inputFluids() > 0) ports.add("east");
            if (table.outputFluids() > 0) ports.add("west");
            for (var grade : family.grades()) {
                String id = family.machineId(grade);
                var recipes = catalog.craftingRecipes().stream()
                        .filter(recipe -> recipe.output().equals("ssite:" + id)).toList();
                check(recipes.size() == 1 && recipes.get(0).count() == 1, "workbench recipe for " + id);
                var parts = recipes.get(0).inputs().stream().flatMap(input -> input.alternatives().stream()).toList();
                check(parts.stream().anyMatch(part -> part.startsWith("gt6ce:casing_machine_"))
                                && parts.stream().allMatch(part -> part.startsWith("gt6ce:") || part.startsWith("minecraft:")),
                        "workbench supply independent of addon machines for " + id);
                check(english.has("block.ssite." + id) && chinese.has("block.ssite." + id), "block names for " + id);
                var states = MaterialReport.readObject(assets.resolve("blockstates/" + id + ".json"))
                        .getAsJsonObject("variants");
                String parent = MaterialReport.readObject(assets.resolve("models/item/" + id + ".json"))
                        .get("parent").getAsString();
                String model = "ssite:block/machine/basic/" + id;
                check(parent.equals(model) && states.size() == 16, "inventory and world states for " + id);
                int rotation = 0;
                for (var facing : List.of("north", "east", "south", "west")) {
                    for (boolean lit : List.of(false, true)) {
                        for (boolean running : List.of(false, true)) {
                            String key = "facing=" + facing + ",lit=" + lit + ",running=" + running;
                            var state = states.getAsJsonObject(key);
                            String suffix = lit ? "_active" : running ? "_running" : "";
                            check(state.get("model").getAsString().equals(model + suffix)
                                            && state.get("y").getAsInt() == rotation, "machine orientation " + id + " " + key);
                        }
                    }
                    rotation += 90;
                }
                var energy = family.machine(grade).energy().type();
                String host = "gt6ce:block/machines/";
                String socket = energy.equals(EnergyType.RU) ? "burnmixer_colored_bottom" : "hull";
                for (String suffix : List.of("", "_running", "_active")) {
                    var json = MaterialReport.readObject(assets.resolve("models/block/machine/basic/" + id + suffix + ".json"));
                    var casing = MaterialReport.readObject(assets.resolve("models/"
                            + json.get("parent").getAsString().substring("ssite:".length()) + ".json"));
                    var body = casing.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces");
                    var overlays = casing.getAsJsonArray("elements").get(1).getAsJsonObject().getAsJsonObject("faces");
                    check(body.size() == 6 && overlays.keySet().equals(ports), "visible ports for " + id);
                    var layer = casing.getAsJsonObject("textures").deepCopy();
                    json.getAsJsonObject("textures").entrySet().forEach(entry -> layer.add(entry.getKey(), entry.getValue()));
                    String port = energy.equals(EnergyType.HU)
                            ? (suffix.isEmpty() ? "catalyticcracker_overlay_bottom" : "crystallisationcrucible_overlay_active_bottom")
                            : energy.equals(EnergyType.RU) ? "burnmixer_overlay_bottom"
                            : (suffix.isEmpty() ? "autocrafter_overlay_bottom" : "autocrafter_overlay_active_bottom");
                    check(layer.get("down").getAsString().equals(host + "shared_overlay/" + port),
                            "energy input for " + id + suffix);
                    check(layer.get("north").getAsString().equals(suffix.equals("_active")
                                    ? front.replace("/overlay/", "/overlay_active/") : front), "process face for " + id);
                    for (var face : body.entrySet()) {
                        var quad = face.getValue().getAsJsonObject();
                        String base = layer.get(quad.get("texture").getAsString().substring(1)).getAsString();
                        String casingName = face.getKey().equals("down") ? socket : "hull";
                        check(quad.get("tintindex").getAsInt() == 0 && base.equals(host + "casing/" + casingName),
                                "material tint for " + id);
                        textures.add(base);
                    }
                    for (String face : ports) {
                        var quad = overlays.getAsJsonObject(face);
                        String overlay = layer.get(face).getAsString();
                        check(!quad.has("tintindex") && quad.get("texture").getAsString().equals("#" + face)
                                        && (face.equals("north") || overlay.startsWith(host + "shared_overlay/")), "untinted port " + id);
                        textures.add(overlay);
                    }
                }
            }
        }
        for (String texture : textures) {
            String[] location = texture.split(":");
            String path = "textures/" + location[1] + ".png";
            if (location[0].equals("gt6ce")) {
                check(MaterialReportTests.class.getResource("/assets/gt6ce/" + path) != null, texture);
            } else {
                check(Files.isRegularFile(assets.resolve(path)), texture);
            }
        }
    }

    private static void contributorCoverage(Path repo) throws Exception {
        MaterialReport.Catalog catalog = MaterialReport.collect(repo, "test");
        processMachineResources(repo, catalog);
        var removals = MaterialReport.contributors(repo, AddonCrucibleContributor.class).stream()
                .flatMap(contributor -> contributor.crucibleRemovals().stream()).toList();
        check(removals.stream().anyMatch(rule -> rule.output().equals("StainlessSteel") && rule.inputs().isEmpty()),
                "crucible service removes all direct stainless steel alloying");
        var veins = MaterialReport.contributors(repo, AddonWorldgenContributor.class).stream()
                .flatMap(contributor -> contributor.oreVeins().stream()).toList();
        check(veins.stream().filter(vein -> vein.name().equals("xenotime") && vein.top().equals("Xenotime")
                        && vein.dimension().equals("minecraft:overworld")).count() == 1,
                "worldgen service contributes one overworld xenotime vein");
        check(catalog.crucibleRecipes().size() == 8,
                "two iron, nickel and chromium choices expand to eight coarse-steel declarations");
        check(catalog.crucibleRecipes().stream().allMatch(r -> r.output().equals("CarburizedStainlessSteel")
                        && r.yield() == 9 && r.parts().stream().mapToLong(part -> part.ratio()).sum() == r.yield()),
                "all crucible charges produce nine coarse-steel units with conserved recipe quantities");
        check(catalog.crucibleRecipes().stream().filter(r -> r.parts().stream().anyMatch(part ->
                        part.material().equals("Chromium") && part.ratio() == 2)).count() == 4,
                "the pure-chromium steel charge pays back the full chromium from one recovered chromite");
        MaterialReport.MaterialRow ferrochromium = materialRow(catalog.materials(), "Ferrochromium");
        check(ferrochromium.uses().stream().filter(e -> e.category().equals("crucible")).count() == 4,
                "crucible alloying contributes downstream evidence outside the chemistry DSL");
        MaterialReport.MaterialRow pipe = materialRow(catalog.materials(), "StainlessSteel316L");
        check(!pipe.capabilities().isEmpty(), "316L pipe declaration is retained as a capability");
        MaterialReport.MaterialRow fiber = materialRow(catalog.materials(), "CarbonFiber");
        check(fiber.forms().stream().anyMatch(f -> f.contains("wireFine")), "explicit material-form requests survive helper expansion");
        MaterialReport.MaterialRow ceramic = materialRow(catalog.materials(), "EngineeringCeramic");
        check(ceramic.forms().stream().anyMatch(f -> f.contains("ceramicClamp")),
                "the P-06 ceramic prefixes are reported as declared forms");
        MaterialReport.MaterialRow carbonCarbon = materialRow(catalog.materials(), "CarbonCarbon");
        check(carbonCarbon.forms().stream().anyMatch(f -> f.contains("carbonCarbonSetter")),
                "carbon-carbon is a material separate from the resin-based composite");
        MaterialReport.MaterialRow ablative = materialRow(catalog.materials(), "AblativeComposite");
        check(ablative.forms().stream().anyMatch(f -> f.contains("ablativeBacking")),
                "the qualified and spent backing identities are reported");
        MaterialReport.MaterialRow silicon = materialRow(catalog.materials(), "Silicon");
        check(silicon.forms().stream().anyMatch(f -> f.contains("wafer")),
                "addon crystal prefixes are reported next to host forms");
        check(catalog.craftingRecipes().stream().anyMatch(r -> r.output().equals("ssite:var_furnace")),
                "repository crafting recipes contribute machine-building evidence");
        MaterialReport.CraftingRecipe furnace = catalog.craftingRecipes().stream()
                .filter(r -> r.output().equals("ssite:reduction_furnace")).findFirst().orElseThrow();
        Set<String> furnaceInputs = furnace.inputs().stream()
                .flatMap(input -> input.alternatives().stream()).collect(Collectors.toSet());
        check(furnaceInputs.equals(Set.of("gt6ce:fire_bricks", "gt6ce:plate_steel",
                        "gt6ce:gear_gt_steel", "gt6ce:casing_machine_steel")),
                "the furnace is craftable from steel, refractory bricks and basic parts before stainless steel");
        var processFurnace = catalog.craftingRecipes().stream()
                .filter(r -> r.output().equals("ssite:process_furnace")).findFirst().orElseThrow();
        check(processFurnace.inputs().stream().flatMap(input -> input.alternatives().stream())
                        .collect(Collectors.toSet()).equals(Set.of("gt6ce:fire_bricks", "gt6ce:plate_stainlesssteel",
                                "minecraft:glass", "gt6ce:casing_machine_stainlesssteel")),
                "the first process furnace needs only ordinary stainless steel, fire bricks and glass");
        check(catalog.craftingRecipes().stream().anyMatch(r -> r.output().equals("ssite:precision_laser_workstation")),
                "the P-01 workstation recipe makes the machine reachable without its own workpieces");
        check(catalog.craftingRecipes().stream().anyMatch(r -> r.output().equals("ssite:fiber_drawing_machine")),
                "the drawing machine is craftable without its own fiber output");
        MaterialReport.CraftingRecipe implanter = catalog.craftingRecipes().stream()
                .filter(r -> r.output().equals("ssite:ion_implanter")).findFirst()
                .orElseThrow(() -> new AssertionError("missing ion implanter crafting recipe"));
        Set<String> implanterInputs = implanter.inputs().stream()
                .flatMap(input -> input.alternatives().stream()).collect(Collectors.toSet());
        check(implanterInputs.containsAll(List.of("ssite:chip_chipelite",
                        "ssite:plate_precisioncasting", "gt6ce:casing_machine_stainlesssteel",
                        "ssite:pipe_small_stainless_steel_316l",
                        "ssite:ceramic_clamp_engineeringceramic")),
                "the ion implanter is craftable from M9 products and the P-06 ceramic clamp");
        check(implanterInputs.stream().noneMatch(id -> id.contains("advanced")
                        || id.contains("program_template") || id.contains("control_module")),
                "the first machine tree has no advanced chip or module prerequisite");
        MaterialReport.CraftingRecipe writer = catalog.craftingRecipes().stream()
                .filter(r -> r.output().equals("ssite:electron_beam_writer")).findFirst()
                .orElseThrow(() -> new AssertionError("missing electron-beam writer crafting recipe"));
        Set<String> writerInputs = writer.inputs().stream()
                .flatMap(input -> input.alternatives().stream()).collect(Collectors.toSet());
        check(writerInputs.containsAll(List.of("gt6ce:circuit_elite", "ssite:chip_chipelite",
                        "gt6ce:casing_machine_stainlesssteel",
                        "ssite:ceramic_clamp_engineeringceramic")),
                "the electron-beam writer uses existing Elite circuits, M9 parts and the ceramic clamp");
        check(writerInputs.stream().noneMatch(id -> id.contains("advanced")
                        || id.contains("program_template") || id.contains("control_module")),
                "the electron-beam writer has no advanced product prerequisite");
        MaterialReport.CraftingRecipe probe = catalog.craftingRecipes().stream()
                .filter(r -> r.output().equals("ssite:fiber_status_probe")).findFirst()
                .orElseThrow(() -> new AssertionError("missing probe crafting recipe"));
        Set<String> probeInputs = probe.inputs().stream()
                .flatMap(input -> input.alternatives().stream()).collect(Collectors.toSet());
        check(probeInputs.containsAll(List.of("ssite:fiber_spool_opticalfiber",
                        "ssite:instrument_shell_stainlesssteel316l", "ssite:chip_chipelite")),
                "the probe consumes the spool, the P-01 shell and the Elite circuit");
    }

    private static void recipeAuditRules() {
        RecipeDeclaration producer = fixture("audit/produce", List.of(),
                List.of(material("dust", "Auditium", 1)), List.of(), List.of(), List.of(), false, List.of());
        RecipeDeclaration consumer = fixture("audit/consume",
                List.of(material("dust", "Auditium", 1)), List.of(), List.of(), List.of(), List.of(), false, List.of());
        RecipeDeclaration tooliumProducer = fixture("audit/toolium-produce", List.of(),
                List.of(material("dust", "Toolium", 1)), List.of(), List.of(), List.of(), false, List.of());
        RecipeDeclaration kept = fixture("audit/keep",
                List.of(material("dust", "Toolium", 1)), List.of(), List.of(), List.of(), List.of(0), false, List.of());
        RecipeDeclaration orphan = fixture("audit/orphan",
                List.of(material("dust", "Orphanium", 1)), List.of(material("dust", "Productium", 1)),
                List.of(), List.of(), List.of(), false, List.of());
        RecipeDeclaration displayProducer = fixture("audit/display-produce", List.of(),
                List.of(material("dust", "Displayium", 1)), List.of(), List.of(), List.of(), true, List.of());
        RecipeDeclaration displayConsumer = fixture("audit/display-consume",
                List.of(material("dust", "Displayium", 1)), List.of(), List.of(), List.of(), List.of(), true, List.of());
        RecipeDeclaration displayOnlyOutput = fixture("audit/display-only-output", List.of(),
                List.of(material("dust", "DisplayOnlyium", 1)), List.of(), List.of(), List.of(), true, List.of());
        RecipeDeclaration plateProducer = fixture("audit/plate-produce", List.of(),
                List.of(new ItemRef(ItemKind.VANILLA, "", "", "ssite:audit_plate", 1, -1)),
                List.of(), List.of(), List.of(), false, List.of());
        RecipeDeclaration namedPlate = fixture("audit/named-plate", List.of(),
                List.of(material("plate", "StainlessSteel316L", 1)), List.of(), List.of(), List.of(),
                false, List.of());
        MaterialReport.CraftingRecipe crafting = new MaterialReport.CraftingRecipe("audit:craft",
                "minecraft:crafting_shaped",
                List.of(new MaterialReport.CraftingInput(List.of("ssite:audit_plate"), 1)),
                "ssite:audit_part", 1, "common/src/main/resources/data/ssite/recipes/audit.json");
        MaterialReport.CraftingRecipe namedCrafting = new MaterialReport.CraftingRecipe("audit:named-craft",
                "minecraft:crafting_shaped",
                List.of(new MaterialReport.CraftingInput(List.of("ssite:plate_stainlesssteel316l"), 1)),
                "ssite:audit_named_part", 1, "common/src/main/resources/data/ssite/recipes/audit.json");
        RecipeAudit.Audit audit = RecipeAudit.analyze(new MaterialReport.Catalog("test", List.of(),
                List.of(producer, consumer, tooliumProducer, kept, orphan, displayProducer, displayConsumer,
                        displayOnlyOutput, plateProducer, namedPlate),
                List.of(), List.of(crafting, namedCrafting), List.of()));
        check(labels(audit.terminals()).contains("dust Toolium"), "kept inputs do not count as consumption");
        check(!labels(audit.terminals()).contains("dust Auditium"), "an executable consumer closes the flow");
        check(!labels(audit.terminals()).contains("dust Displayium"),
                "display consumers remain declared flow evidence and are marked in the report");
        check(!labels(audit.terminals()).contains("ssite:audit_plate"), "crafting inputs close the raw item flow");
        check(!labels(audit.terminals()).contains("plate StainlessSteel316L"),
                "addon item IDs map to their declared material forms");
        check(labels(audit.externalInputs()).contains("dust Orphanium"),
                "a consumed input without an addon producer is external");
        check(!labels(audit.externalInputs()).contains("dust Productium"), "a produced output is not external");
        check(flow(audit.terminals(), "dust DisplayOnlyium").producers().get(0).category().equals("display"),
                "the terminal entry retains its display-only producer evidence");

        var crucible = new gregtech.api.addon.recipe.CrucibleReactionDeclaration("CrucibleMetal", 9,
                List.of(new gregtech.api.addon.recipe.CrucibleReactionDeclaration.Part("SlagMetal", 1)));
        RecipeDeclaration crucibleConsumer = fixture("audit/crucible-consume",
                List.of(material("dust", "CrucibleMetal", 1)), List.of(), List.of(), List.of(), List.of(),
                false, List.of());
        RecipeDeclaration slagProducer = fixture("audit/slag-produce", List.of(),
                List.of(material("dust", "SlagMetal", 1)), List.of(), List.of(), List.of(), false, List.of());
        RecipeAudit.Audit materialLevel = RecipeAudit.analyze(new MaterialReport.Catalog("test", List.of(),
                List.of(crucibleConsumer, slagProducer), List.of(crucible), List.of(), List.of()));
        check(!labels(materialLevel.externalInputs()).contains("dust CrucibleMetal"),
                "a crucible output is a material-level source for its forms");
        check(!labels(materialLevel.terminals()).contains("dust SlagMetal"),
                "a crucible part is a material-level consumer for its forms");

        RecipeDeclaration duplicateA = fixture("audit/duplicate-a",
                List.of(material("dust", "Dupium", 1)), List.of(material("dust", "DupiumOxide", 1)),
                List.of(), List.of(), List.of(), false, List.of());
        RecipeDeclaration duplicateB = fixture("audit/duplicate-b",
                List.of(material("dust", "Dupium", 1)), List.of(material("dust", "DupiumOxide", 1)),
                List.of(), List.of(), List.of(), false, List.of());
        RecipeAudit.Audit duplicates = RecipeAudit.analyze(new MaterialReport.Catalog("test", List.of(),
                List.of(duplicateA, duplicateB), List.of(), List.of(), List.of()));
        check(duplicates.duplicates().size() == 1
                        && Set.copyOf(duplicates.duplicates().get(0).recipes())
                        .equals(Set.of("audit/duplicate-a", "audit/duplicate-b")),
                "identical executable declarations become one duplicate group");

        RecipeDeclaration bad = new RecipeDeclaration("gt.recipe.mixer", "audit/bad",
                List.of(new ItemRef(ItemKind.MATERIAL, "dust", "BadInput", "", 0, -1)),
                List.of(new ItemRef(ItemKind.MATERIAL, "dust", "BadOutput", "", -1, -1)),
                List.of(new FluidRef("GenLiquid_Bad", 0)), List.of(), 0, 0,
                List.of(20000), List.of(4), false, List.of(), new Source("fixture.java", 1), null);
        RecipeDeclaration selectorOutput = fixture("audit/selector-output", List.of(),
                List.of(new ItemRef(ItemKind.SELECTOR, "", "", "", 1, 2)), List.of(), List.of(), List.of(),
                false, List.of());
        RecipeDeclaration noOutput = fixture("audit/no-output", List.of(), List.of(),
                List.of(), List.of(), List.of(), false, List.of());
        Set<String> categories = RecipeAudit.analyze(new MaterialReport.Catalog("test", List.of(),
                        List.of(bad, selectorOutput, noOutput), List.of(), List.of(), List.of()))
                .issues().stream().map(RecipeAudit.Issue::category).collect(Collectors.toSet());
        check(categories.containsAll(Set.of("非正时长", "零能耗", "非正物品数量", "非正流体数量",
                        "保留槽越界", "概率越界", "选择器产物", "无产物")),
                "structural checks report every nonpositive or unresolvable declaration");
    }

    private static void duplicateAuditPreservesSlotsAndConditions() {
        ItemRef iron = material("dust", "Iron", 1);
        ItemRef gold = material("dust", "Gold", 1);
        List<ItemRef> ordered = List.of(iron, gold), swapped = List.of(gold, iron);
        List<Integer> odds = List.of(10000, 5000);
        List<RecipeDeclaration> rows = List.of(
                candidate("base", ordered, 0, ordered, odds, List.of()),
                candidate("swapped-input", swapped, 0, ordered, odds, List.of()),
                candidate("kept", ordered, 1, ordered, odds, List.of()),
                candidate("swapped-output", ordered, 0, swapped, odds, List.of()),
                candidate("chances", ordered, 0, ordered, List.of(5000, 10000), List.of()),
                candidate("condition", ordered, 0, ordered, odds, List.of(new DistinctFluids("A", "B"))));
        var audit = RecipeAudit.analyze(new MaterialReport.Catalog("test", List.of(), rows,
                List.of(), List.of(), List.of()));
        check(audit.duplicates().isEmpty(), "exact duplicates preserve slot order, kept inputs, chances and conditions");
        check(audit.diagnostics().stream().anyMatch(line -> line.contains("1 条非展示声明要求流体")),
                "conditional declarations have their own count");
    }

    private static RecipeDeclaration candidate(String label, List<ItemRef> inputs, int kept,
            List<ItemRef> outputs, List<Integer> chances, List<DistinctFluids> conditions) {
        return new RecipeDeclaration("gt.recipe.mixer", label, inputs, outputs, List.of(), List.of(), 100, 16,
                chances, List.of(kept), false, conditions, new Source("fixture.java", 1), null);
    }

    private static void recipeAuditCatalog(Path repo, String loader) throws Exception {
        MaterialReport.Catalog catalog = MaterialReport.collect(repo, loader);
        RecipeAudit.Audit audit = RecipeAudit.analyze(catalog);
        check(audit.declarations() == catalog.recipes().size(), "recipe audit covers every declaration");
        check(audit.executable() + audit.display() == audit.declarations(),
                "the legacy executable field counts all non-display declarations");
        check(audit.displayRows().size() == audit.display(), "every display row is listed");
        check(audit.maps().stream().mapToInt(RecipeAudit.MapCount::total).sum() == audit.declarations(),
                "map counts account for every declaration");
        for (RecipeAudit.Flow flow : audit.terminals())
            check(!flow.producers().isEmpty() && flow.consumers().isEmpty(),
                    "terminal flow retains only producer evidence: " + flow.key());
        for (RecipeAudit.Flow flow : audit.externalInputs())
            check(flow.producers().isEmpty() && !flow.consumers().isEmpty(),
                    "external flow retains only consumer evidence: " + flow.key());
        withTemporaryDirectory(temp -> {
            RecipeAudit.write(audit, repo, temp);
            byte[] markdown = Files.readAllBytes(temp.resolve("recipe-audit.md"));
            byte[] json = Files.readAllBytes(temp.resolve("recipe-audit.json"));
            String report = new String(markdown, StandardCharsets.UTF_8);
            check(report.contains("## 终端产物") && report.contains("非展示声明") && !report.contains("可执行"),
                    "the audit reports declarations without assuming machine availability");
            check(!report.contains("gt.recipe.calciner") && report.contains("ssite.recipe.calcining_furnace"),
                    "all former calciner declarations have an equipment route");
            RecipeAudit.write(audit, repo, temp);
            check(Arrays.equals(markdown, Files.readAllBytes(temp.resolve("recipe-audit.md"))),
                    "recipe audit markdown is deterministic");
            check(Arrays.equals(json, Files.readAllBytes(temp.resolve("recipe-audit.json"))),
                    "recipe audit JSON is deterministic");
            ContentReference.write(catalog, repo, temp);
            JsonObject reference = MaterialReport.readObject(temp.resolve("reference.json"));
            String html = Files.readString(temp.resolve("reference.html"));
            Set<String> direct = new LinkedHashSet<>();
            for (var entry : reference.getAsJsonArray("objects")) {
                JsonObject object = entry.getAsJsonObject();
                if (!object.get("kind").getAsString().equals("独立物品")) continue;
                String id = object.get("id").getAsString();
                check(html.contains(id) && Files.isRegularFile(repo.resolve(object.get("source").getAsString())),
                        "standalone item is linked from the reference: " + id);
                direct.add(id);
            }
            check(direct.equals(Set.of("ssite:cd_record", "ssite:vinyl_record", "ssite:fiberglass_wind_rotor")),
                    "the loader reference includes all standalone items");
        });
    }

    private static List<String> labels(List<RecipeAudit.Flow> flows) {
        return flows.stream().map(RecipeAudit.Flow::label).toList();
    }

    private static RecipeAudit.Flow flow(List<RecipeAudit.Flow> flows, String label) {
        return flows.stream().filter(flow -> flow.label().equals(label)).findFirst()
                .orElseThrow(() -> new AssertionError("missing audited flow: " + label));
    }

    private static void malformedNotesFail() throws Exception {
        withTemporaryDirectory(temp -> {
            Path notes = temp.resolve("notes.json");
            Files.writeString(notes, "{broken", StandardCharsets.UTF_8);
            expectFailure(() -> MaterialReport.readIntents(notes, Set.of(), new ArrayList<>()), "malformed JSON cannot silently erase intentions");
            Files.writeString(notes, """
                    {"version":1,"groups":[{"materials":["Polypropylene"],"stage":"M9",
                     "component":"fixture","destination":"fixture","status":"complete","source":"docs/inspiration.md"}]}
                    """, StandardCharsets.UTF_8);
            expectFailure(() -> MaterialReport.readIntents(notes, Set.of("Polypropylene"), new ArrayList<>()),
                    "unsupported completion status is rejected rather than overriding code facts");
        });
    }

    private static void renderingAndDeterministicOutput(Path repo) throws Exception {
        withTemporaryDirectory(temp -> {
            String unsafe = "<script>alert('fixture')</script> | cell";
            MaterialReport.MaterialRow material = new MaterialReport.MaterialRow("material:Fixture", "material", "Fixture",
                    unsafe, "ssite", List.of("dust"), List.of(), List.of(), List.of(), List.of());
            MaterialReport.Catalog catalog = new MaterialReport.Catalog("test", List.of(material), List.of(), List.of(), List.of(), List.of());
            String html = MaterialReport.html(catalog, repo, temp);
            String markdown = MaterialReport.markdown(catalog, repo, temp);
            check(!html.contains(unsafe) && html.contains("&lt;script&gt;"), "HTML treats display names as text");
            check(!markdown.contains(unsafe) && (markdown.contains("\\| cell") || markdown.contains("&#124; cell")),
                    "Markdown names cannot split table columns or inject raw script markup");
            MaterialReport.write(catalog, repo, temp);
            List<String> names = List.of("index.html", "materials.md", "catalog.json");
            List<byte[]> first = new ArrayList<>();
            for (String name : names) first.add(Files.readAllBytes(temp.resolve(name)));
            MaterialReport.write(catalog, repo, temp);
            for (int i = 0; i < names.size(); i++)
                check(Arrays.equals(first.get(i), Files.readAllBytes(temp.resolve(names.get(i)))), "repeat output is deterministic: " + names.get(i));
        });
    }

    private static RecipeDeclaration row(List<RecipeDeclaration> rows, String label) {
        List<RecipeDeclaration> found = rows.stream().filter(r -> r.label().equals(label)).toList();
        check(found.size() == 1, "one declaration for " + label);
        return found.get(0);
    }

    private static RecipeDeclaration row(List<RecipeDeclaration> rows, String map, String label) {
        return row(rows.stream().filter(r -> r.map().equals(map)).toList(), label);
    }

    private static ItemRef material(String prefix, String name, int count) {
        return new ItemRef(ItemKind.MATERIAL, prefix, name, "", count, -1);
    }

    private static MaterialReport.MaterialRow materialRow(List<MaterialReport.MaterialRow> rows, String name) {
        return rows.stream().filter(r -> r.name().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("missing material evidence: " + name));
    }

    private static RecipeDeclaration fixture(String label, List<ItemRef> inputs, List<ItemRef> outputs,
            List<FluidRef> fluidInputs, List<FluidRef> fluidOutputs, List<Integer> kept, boolean display,
            List<DistinctFluids> conditions) {
        return new RecipeDeclaration("gt.recipe.mixer", label, inputs, outputs, fluidInputs, fluidOutputs, 100, 16,
                List.of(), kept, display, conditions, new Source("fixture.java", 1), null);
    }

    private static void expectUnsupported(Action action, String message) throws Exception {
        try {
            action.run();
        } catch (UnsupportedOperationException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    private static void expectFailure(Action action, String message) throws Exception {
        try {
            action.run();
        } catch (IllegalArgumentException | JsonParseException | IOException expected) {
            return;
        }
        throw new AssertionError(message);
    }

    private static void withTemporaryDirectory(TemporaryAction action) throws Exception {
        Path owned = Files.createTempDirectory("ssite-material-report-test-").toAbsolutePath().normalize();
        try {
            action.run(owned);
        } finally {
            try (var entries = Files.walk(owned)) {
                for (Path path : entries.sorted(Comparator.reverseOrder()).toList()) {
                    Path target = path.toAbsolutePath().normalize();
                    if (!target.startsWith(owned)) throw new IOException("Refusing to remove a path outside the test directory");
                    Files.deleteIfExists(target);
                }
            }
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface
    private interface Action { void run() throws Exception; }

    @FunctionalInterface
    private interface TemporaryAction { void run(Path directory) throws Exception; }
}
