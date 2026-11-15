package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.SsiteAddon;
import gregtech.api.addon.machine.AddonMachine;
import gregtech.api.addon.machine.AddonMachineContributor;
import gregtech.api.addon.machine.BehaviorMachine;
import gregtech.api.addon.recipe.RecipeTable;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;

import java.util.List;

/** Common layout for the three sealed process chambers; all process conditions live in the behavior. */
public final class ExoticProcessMachines implements AddonMachineContributor {
    @Override public String addonId() { return SsiteAddon.MOD_ID; }

    @Override public List<AddonMachine> addonMachines() {
        return ExoticProcessCatalog.MACHINES.stream().map(ExoticProcessMachines::machine).toList();
    }

    private static AddonMachine machine(String type) {
        return BehaviorMachine.builder(MachineCasing.builder(type, "TungstenSteel")
                        .machineType(type).tier(4).build())
                .energy(EnergyInput.builder(EnergyType.EU, 512).anyPacket()
                        .faces(MachineFace.BACK).capacity(ExoticProcessCore.EU_CAPACITY).build())
                .gui("ssite:textures/gui/aod_converter.png").recipeMaps(ExoticProcessCatalog.map(type))
                .energyGauge(102, 8)
                .item(64, 8, BehaviorMachine.SlotRole.INPUT)
                .item(82, 8, BehaviorMachine.SlotRole.INPUT)
                .item(64, 48, BehaviorMachine.SlotRole.OUTPUT)
                .item(82, 48, BehaviorMachine.SlotRole.OUTPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 8, 8, BehaviorMachine.SlotRole.INPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 26, 8, BehaviorMachine.SlotRole.INPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 116, 8, BehaviorMachine.SlotRole.OUTPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 134, 8, BehaviorMachine.SlotRole.OUTPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 44, 8, BehaviorMachine.SlotRole.INPUT)
                .fluid(ExoticProcessCore.TANK_CAPACITY, 152, 8, BehaviorMachine.SlotRole.INPUT)
                .progress(70, 30)
                .clientState(ExoticProcessCore.K_STATUS, ExoticProcessCore.K_TEMPERATURE,
                        ExoticProcessCore.K_HOT, ExoticProcessCore.K_PRESSURE, ExoticProcessCore.K_PROGRESS,
                        ExoticProcessCore.K_RECIPE, ExoticProcessCore.K_DURATION)
                .io(MachineIo.builder().itemInputs(MachineFace.TOP).itemOutputs(MachineFace.BOTTOM)
                        .fluidInputs(MachineFace.LEFT).fluidOutputs(MachineFace.RIGHT).build())
                .build();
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
