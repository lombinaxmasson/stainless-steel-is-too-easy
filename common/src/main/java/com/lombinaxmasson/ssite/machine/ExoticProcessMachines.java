package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;
import gregtech.api.addon.recipe.RecipeTable;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;

import java.util.List;

/** Common layout for the three sealed process chambers; all process conditions live in the behavior. */
public final class ExoticProcessMachines {
    public static List<MachineDefinition> machineDefinitions() {
        return java.util.stream.Stream.concat(ExoticProcessCatalog.MACHINES.stream(),
                java.util.stream.Stream.of(LargeProcessReactorStructure.MACHINE_TYPE))
                .map(ExoticProcessMachines::machine).toList();
    }

    private static MachineDefinition machine(String type) {
        boolean large = LargeProcessReactorStructure.MACHINE_TYPE.equals(type);
        var builder = MachineDefinition.builder(MachineCasing.builder(type, "TungstenSteel")
                        .machineType(type).tier(4).build())
                .energy(EnergyInput.builder(EnergyType.EU, 512).anyPacket()
                        .faces(MachineFace.BACK).capacity(ExoticProcessCore.EU_CAPACITY).build());
        if (large) return LargeProcessReactorPanel.layout(builder)
                .recipeMaps(ExoticProcessCatalog.MACHINES.stream().map(ExoticProcessCatalog::map).toArray(String[]::new))
                .auxiliaryEnergy(EnergyInput.builder(EnergyType.HU, LargeProcessReactorStructure.HEAT_PER_TICK)
                        .anyPacket().faces(MachineFace.BOTTOM).capacity(16_000).build())
                .clientState(ExoticProcessCore.K_FORMED, ExoticProcessCore.K_STATUS,
                        ExoticProcessCore.K_TEMPERATURE, ExoticProcessCore.K_PRESSURE, ExoticProcessCore.K_RECIPE,
                        ExoticProcessCore.K_HOT, ExoticProcessCore.K_PROGRESS, ExoticProcessCore.K_DURATION)
                .io(MachineIo.builder().build()).build();
        return builder.gui("ssite:textures/gui/aod_converter.png")
                .energyGauge(102, 8)
                .item(64, 8, MachineDefinition.SlotRole.INPUT)
                .item(82, 8, MachineDefinition.SlotRole.INPUT)
                .item(64, 48, MachineDefinition.SlotRole.OUTPUT)
                .item(82, 48, MachineDefinition.SlotRole.OUTPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 8, 8, MachineDefinition.SlotRole.INPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 26, 8, MachineDefinition.SlotRole.INPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 116, 8, MachineDefinition.SlotRole.OUTPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 134, 8, MachineDefinition.SlotRole.OUTPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 44, 8, MachineDefinition.SlotRole.INPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 152, 8, MachineDefinition.SlotRole.INPUT)
                .progress(70, 30)
                .clientState(ExoticProcessCore.K_STATUS, ExoticProcessCore.K_TEMPERATURE,
                        ExoticProcessCore.K_HOT, ExoticProcessCore.K_PRESSURE, ExoticProcessCore.K_PROGRESS,
                        ExoticProcessCore.K_RECIPE, ExoticProcessCore.K_DURATION)
                .recipeMaps(ExoticProcessCatalog.map(type))
                .io(MachineIo.builder().itemInputs(MachineFace.TOP).itemOutputs(MachineFace.BOTTOM)
                        .fluidInputs(MachineFace.LEFT).fluidOutputs(MachineFace.RIGHT).build()).build();
    }

    public static RecipeTable table(String type) {
        String title = switch (type) {
            case ExoticProcessCatalog.DIGESTER -> "Pressurized Naquadah Leaching";
            case ExoticProcessCatalog.SALT -> "Dry Fluoride Salt Processing";
            case ExoticProcessCatalog.DEPOSITION -> "Low-pressure Iodide Deposition";
            default -> throw new IllegalArgumentException(type);
        };
        return RecipeTable.machine(ExoticProcessCatalog.map(type)).title(title)
                .gui("ssite:textures/gui/recipes/aod.png")
                .inputItems(2).outputItems(2).minimalInputItems(0)
                .inputFluids(2).outputFluids(2).minimalInputFluids(0).minimalInputs(1)
                .needsOutputs(true).build();
    }
}
