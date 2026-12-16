package com.lombinaxmasson.ssite.machine;

import gregtech.api.energy.EnergyType;
import gregtech.api.addon.machine.AddonMachine;
import gregtech.api.addon.machine.AddonMachineContributor;
import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;
import gregtech.api.multiblock.CellMatch;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyOutput;
import gregtech.api.addon.pipe.FluidPipeDeclaration;
import gregtech.api.addon.machine.LayoutPart;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;
import gregtech.api.addon.machine.PartSlots;
import gregtech.api.addon.machine.PartTanks;
import gregtech.api.addon.recipe.RecipeTable;
import gregtech.api.multiblock.StructureLayout;
import gregtech.api.multiblock.StructureRole;
import com.lombinaxmasson.ssite.SsiteAddon;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** AOD converter machines, their one-block lid layout and the acid-proof 316L pipe. */
public final class SsiteMachines implements AddonMachineContributor {
    /** Display-only table: the converter refines in its behavior, not by crafting these rows. */
    public static final String AOD_MAP = "ssite.recipe.aod";
    /** Display-only table for the VAR arc furnace's remelting and alloying ratios. */
    public static final String VAR_MAP = "ssite.recipe.var";

    private static final MachineFace[] HOT_FACES = {
            MachineFace.BOTTOM, MachineFace.FRONT, MachineFace.LEFT, MachineFace.RIGHT, MachineFace.BACK};
    private static final MachineFace[] GAS_FACES = {
            MachineFace.FRONT, MachineFace.LEFT, MachineFace.RIGHT, MachineFace.BACK};

    @Override
    public String addonId() {
        return SsiteAddon.MOD_ID;
    }

    @Override
    public List<RecipeTable> recipeTables() {
        List<RecipeTable> tables = new ArrayList<>(List.of(
                RecipeTable.machine(LARGE_AOD_MAP)
                        .title("Large AOD Refining")
                        .gui("ssite:textures/gui/recipes/aod.png")
                        .inputItems(4).outputItems(2).minimalInputItems(1)
                        .inputFluids(2).minimalInputFluids(1).minimalInputs(2).needsOutputs(true).build(),
                RecipeTable.machine(AOD_MAP)
                        .title("AOD Refining")
                        .gui("ssite:textures/gui/recipes/aod.png")
                        .inputItems(4)
                        .outputItems(2)
                        .minimalInputItems(1)
                        .inputFluids(1)
                        .minimalInputFluids(1)
                        .minimalInputs(2)
                        .needsOutputs(true)
                        .build(),
                RecipeTable.machine(VAR_MAP)
                        .title("VAR Arc Remelting")
                        .gui("ssite:textures/gui/recipes/aod.png")
                        .inputItems(3)
                        .outputItems(1)
                        .minimalInputItems(1)
                        .inputFluids(1)
                        .minimalInputFluids(1)
                        .minimalInputs(1)
                        .needsOutputs(true)
                        .build(),
                RecipeTable.machine(IrradiationReactorMachines.MAP)
                        .title("Thorium Blanket Irradiation")
                        .gui("ssite:textures/gui/recipes/aod.png")
                        .inputItems(1)
                        .outputItems(1)
                        .minimalInputItems(1)
                        .minimalInputs(1)
                        .build(),
                CoalGasifierMachines.recipeTable(),
                ExoticProcessMachines.table(ExoticProcessCatalog.DIGESTER),
                ExoticProcessMachines.table(ExoticProcessCatalog.SALT),
                ExoticProcessMachines.table(ExoticProcessCatalog.DEPOSITION)));
        for (ReactorTier tier : ReactorTier.values()) tables.add(ExoticProcessMachines.table(tier.type()));
        for (ProcessMachines process : ProcessMachines.values()) tables.add(process.table());
        tables.addAll(List.of(
                PrecisionMachines.recipeTable(),
                PowderManufacturingMachines.recipeTable(),
                FiberOpticMachines.recipeTable(),
                AdvancedSemiconductorMachines.implanterTable(),
                AdvancedSemiconductorMachines.electronBeamTable(),
                RecordMachines.recipeTable()));
        return List.copyOf(tables);
    }

    @Override
    public List<AddonMachine> addonMachines() {
        List<AddonMachine> machines = new ArrayList<>();
        machines.addAll(new PrecisionMachines().addonMachines());
        machines.addAll(new FiberOpticMachines().addonMachines());
        for (ProcessMachines process : ProcessMachines.values()) {
            for (var grade : process.grades()) machines.add(process.machine(grade));
        }
        machines.addAll(new RecordMachines().addonMachines());
        return List.copyOf(machines);
    }

    public static List<MachineDefinition> machineDefinitions() {
        List<MachineDefinition> machines = new ArrayList<>();
        for (AodTier tier : AodTier.values()) {
            machines.add(converter(tier));
            machines.add(largeConverter(tier));
        }
        machines.add(varFurnace());
        machines.addAll(FluidizedBedMachines.machineDefinitions());
        machines.addAll(IrradiationReactorMachines.machineDefinitions());
        machines.addAll(PowderManufacturingMachines.machineDefinitions());
        machines.add(FiberOpticMachines.probe());
        machines.addAll(AdvancedSemiconductorMachines.machineDefinitions());
        machines.addAll(ProcessEnvironmentMachines.machineDefinitions());
        machines.addAll(GasFieldExtractorMachines.machineDefinitions());
        machines.addAll(CoalGasifierMachines.machineDefinitions());
        machines.addAll(ExoticProcessMachines.machineDefinitions());
        machines.addAll(ChemicalLoopingMachines.machineDefinitions());
        machines.add(windTurbine());
        machines.addAll(HeatTransportMachines.machineDefinitions());
        for (LogisticsDevice device : LogisticsDevice.values()) machines.add(device.definition());
        machines.add(ReactorInstruments.definition());
        return List.copyOf(machines);
    }

    /** Machine items first (small AOD, large AOD, VAR), then every other item in the addon namespace. */
    public static List<ItemStack> creativeStacks() {
        List<ItemStack> stacks = new ArrayList<>();
        Set<Item> added = new LinkedHashSet<>();
        List<String> machines = new ArrayList<>();
        for (AodTier tier : AodTier.values()) {
            machines.add(tier.machineType());
            machines.add(tier.largeMachineType());
        }
        machines.add(VarFurnaceCore.MACHINE_TYPE);
        machines.add(FluidizedBedCore.MACHINE_TYPE);
        machines.add(IrradiationReactorCore.MACHINE_TYPE);
        machines.add(PrecisionMachines.MACHINE_TYPE);
        machines.add(PowderManufacturingMachines.MACHINE_TYPE);
        machines.add(FiberOpticMachines.MACHINE_TYPE);
        machines.add(FiberOpticMachines.PROBE_TYPE);
        machines.add(IonImplanterCore.MACHINE_TYPE);
        machines.add(ElectronBeamCore.MACHINE_TYPE);
        machines.add(ProcessEnvironmentMachines.CONTROLLER);
        machines.add(ProcessEnvironmentMachines.VENT);
        machines.add(ProcessEnvironmentMachines.THERMOSTAT);
        machines.add(GasFieldExtractorCore.MACHINE_TYPE);
        machines.add(CoalGasifierCore.MACHINE_TYPE);
        machines.addAll(ExoticProcessCatalog.MACHINES);
        for (ReactorTier tier : ReactorTier.values()) machines.add(tier.type());
        for (ProcessMachines process : ProcessMachines.values()) {
            for (var grade : process.grades()) machines.add(process.machineId(grade));
        }
        machines.add(FuelReactorCore.MACHINE_TYPE);
        machines.add(AirReactorCore.MACHINE_TYPE);
        machines.add(RecordMachines.MACHINE_TYPE);
        machines.add(WindTurbineCore.MACHINE_TYPE);
        machines.add(HeatTransportMachines.DUCT);
        machines.add(HeatTransportMachines.PLATE);
        for (String path : machines) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.tryBuild(SsiteAddon.MOD_ID, path));
            if (item != Items.AIR && added.add(item)) stacks.add(new ItemStack(item));
        }
        for (Item item : BuiltInRegistries.ITEM) {
            if (SsiteAddon.MOD_ID.equals(BuiltInRegistries.ITEM.getKey(item).getNamespace()) && added.add(item))
                stacks.add(new ItemStack(item));
        }
        return stacks;
    }

    private static MachineDefinition windTurbine() {
        return MachineDefinition.builder(MachineCasing.builder(WindTurbineCore.MACHINE_TYPE, "StainlessSteel")
                        .machineType(WindTurbineCore.MACHINE_TYPE).tier(5).build())
                .generatedEnergy(EnergyOutput.builder(EnergyType.RU, WindTurbinePower.RATED_RU, 1)
                        .minSize(WindTurbinePower.RATED_RU).faces(MachineFace.BACK).build(),
                        WindTurbinePower.BUFFER_RU)
                .gui("ssite:textures/gui/aod_converter.png")
                .item(80, 26, MachineDefinition.SlotRole.INPUT)
                .progress(8, 62)
                .clientState(WindTurbineCore.K_ROTOR, WindTurbineCore.K_SPEED)
                .build();
    }

    public static List<StructureLayout> controllerLayouts() {
        List<StructureLayout> layouts = new ArrayList<>();
        for (AodTier tier : AodTier.values()) {
            layouts.add(LargeAodStructure.layout(tier));
            layouts.add(StructureLayout.builder(tier.machineType())
                    .cell(0, 1, 0, CellMatch.part(MoltenPool.LID_PART), StructureRole.CASING)
                    .build());
        }
        layouts.add(StructureLayout.builder(VarFurnaceCore.MACHINE_TYPE)
                .cell(0, 1, 0, CellMatch.part(MoltenPool.LID_PART), StructureRole.CASING)
                .build());
        layouts.addAll(new FluidizedBedMachines().structureLayouts());
        layouts.addAll(new IrradiationReactorMachines().structureLayouts());
        layouts.addAll(new GasFieldExtractorMachines().structureLayouts());
        for (ReactorTier tier : ReactorTier.values()) layouts.add(LargeProcessReactorStructure.layout(tier));
        return List.copyOf(layouts);
    }

    @Override
    public List<LayoutPart> layoutParts() {
        List<LayoutPart> parts = new ArrayList<>();
        parts.add(lid(MoltenPool.LID_PART));
        parts.add(lid(LargeAodStructure.LID));
        for (AodTier tier : AodTier.values()) parts.add(LayoutPart.builder(tier.largeCasing(), tier.material())
                .hardness(8).texture("block/machine/aod_converter/" + tier.suffix() + "_side").build());
        for (String gas : List.of(LargeAodStructure.OXYGEN, LargeAodStructure.ARGON))
            parts.add(LayoutPart.builder(gas, "StainlessSteel")
                    .hardness(8).texture("block/aod_lid")
                    .tanks(PartTanks.builder(1).capacity(32000).insert(GAS_FACES).build())
                    .build());
        parts.addAll(new FluidizedBedMachines().layoutParts());
        parts.addAll(new GasFieldExtractorMachines().layoutParts());
        parts.addAll(new IrradiationReactorMachines().layoutParts());
        parts.addAll(new ProcessEnvironmentMachines().layoutParts());
        parts.addAll(LargeProcessReactorStructure.parts());
        return List.copyOf(parts);
    }

    private static LayoutPart lid(String name) {
        return LayoutPart.builder(name, "Steel")
                .hardness(6.0F)
                .texture("block/aod_lid")
                .slots(name.equals(LargeAodStructure.LID)
                        ? PartSlots.builder(2).insert(MachineFace.TOP).extract(MachineFace.TOP).build()
                        : PartSlots.builder(1).insert(MachineFace.TOP).build())
                .use()
                .tick()
                .field("open")
                .field("lid.mode")
                .build();
    }

    private static MachineDefinition largeConverter(AodTier tier) {
        return MachineDefinition.builder(MachineCasing.builder(tier.largeMachineType(), tier.material())
                        .machineType(tier.largeMachineType()).tier(3).build())
                // SDK requires one local face. BACK is buried against a mandatory wall; real HU enters via the sole.
                .energy(EnergyInput.builder(EnergyType.HU, 2304).anyPacket().capacity(9_000_000L).faces(MachineFace.BACK).build())
                .gui("ssite:textures/gui/aod_converter.png")
                .recipeMaps(LARGE_AOD_MAP)
                .clientState("structure.formed", MoltenPool.K_TEMP, "pool.amount",
                        MoltenPool.K_SURFACE_MATERIAL, MoltenPool.K_SURFACE_FILL, MoltenPool.K_SURFACE_MOLTEN)
                .item(44, 26, MachineDefinition.SlotRole.INPUT)
                .item(116, 26, MachineDefinition.SlotRole.OUTPUT)
                .io(MachineIo.builder().build())
                .build();
    }

    public static final String LARGE_AOD_MAP = "ssite.recipe.large_aod";

    /** Acid-proof 316L line. Temperature 0 uses the material melting point times 1.25. */
    @Override
    public List<FluidPipeDeclaration> fluidPipes() {
        return List.of(new FluidPipeDeclaration(
                "stainless_steel_316l", "StainlessSteel316L", 300, true, true, false, false, 0, 0));
    }

    private static MachineDefinition varFurnace() {
        return MachineDefinition.builder(MachineCasing.builder(VarFurnaceCore.MACHINE_TYPE, "Copper")
                        .machineType(VarFurnaceCore.MACHINE_TYPE)
                        .tier(3)
                        .build())
                .energy(EnergyInput.builder(EnergyType.EU, 512).anyPacket().capacity(1_000_000L)
                        .faces(HOT_FACES).build())
                .gui("ssite:textures/gui/aod_converter.png")
                .recipeMaps(VAR_MAP)
                .clientState(MoltenPool.K_TEMP, MoltenPool.K_SURFACE_MATERIAL,
                        MoltenPool.K_SURFACE_FILL, MoltenPool.K_SURFACE_MOLTEN)
                .item(44, 26, MachineDefinition.SlotRole.INPUT)
                .fluid(8000, 152, 8, MachineDefinition.SlotRole.INPUT)
                .io(MachineIo.builder()
                        .itemInputs(MachineFace.TOP)
                        .itemOutputs(MachineFace.BOTTOM, MachineFace.LEFT, MachineFace.RIGHT, MachineFace.BACK)
                        .fluidInputs(GAS_FACES)
                        .build())
                .build();
    }

    private static MachineDefinition converter(AodTier tier) {
        return MachineDefinition.builder(MachineCasing.builder(tier.machineType(), tier.material())
                        .machineType(tier.machineType())
                        .tier(2)
                        .build())
                .energy(EnergyInput.builder(EnergyType.HU, 256).anyPacket().capacity(1_000_000L)
                        .faces(HOT_FACES).build())
                .auxiliaryEnergy(EnergyInput.builder(EnergyType.KU, 64).anyPacket().capacity(64_000L)
                        .faces(HOT_FACES).build())
                .gui("ssite:textures/gui/aod_converter.png")
                .recipeMaps(AOD_MAP)
                .clientState(MoltenPool.K_TEMP, MoltenPool.K_SURFACE_MATERIAL,
                        MoltenPool.K_SURFACE_FILL, MoltenPool.K_SURFACE_MOLTEN)
                .item(44, 26, MachineDefinition.SlotRole.INPUT)
                .item(116, 26, MachineDefinition.SlotRole.OUTPUT)
                .fluid(8000, 152, 8, MachineDefinition.SlotRole.INPUT)
                .io(MachineIo.builder()
                        .itemInputs(MachineFace.TOP)
                        .itemOutputs(MachineFace.BOTTOM, MachineFace.LEFT, MachineFace.RIGHT, MachineFace.BACK)
                        .fluidInputs(GAS_FACES)
                        .build())
                .build();
    }
}
