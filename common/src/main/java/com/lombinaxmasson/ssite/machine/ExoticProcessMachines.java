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
                java.util.Arrays.stream(ReactorTier.values()).map(ReactorTier::type))
                .map(ExoticProcessMachines::machine).toList();
    }

    private static MachineDefinition machine(String type) {
        ReactorTier tier = ReactorTier.of(type);
        // The original controller may still have one reserved batch on its old power supply.
        var power = tier == null ? EnergyInput.builder(EnergyType.EU, 512).anyPacket()
                : EnergyInput.builder(EnergyType.EU, tier.voltage())
                        .range(tier == ReactorTier.IV ? 1 : tier.voltage() / 4 + 1, tier.voltage());
        var builder = MachineDefinition.builder(MachineCasing.builder(type, "TungstenSteel")
                        .machineType(type).tier(tier == null ? 4 : tier.tier()).build())
                .energy(power.faces(MachineFace.BACK).capacity(ExoticProcessCore.EU_CAPACITY).build());
        if (tier != null) return LargeProcessReactorPanel.layout(builder)
                .recipeMaps(ExoticProcessCatalog.map(type))
                .auxiliaryEnergy(EnergyInput.builder(EnergyType.HU, tier.heatLimit())
                        .range(1, tier.heatLimit()).faces(MachineFace.BOTTOM)
                        .capacity(Math.max(16_000, 2 * tier.heatLimit())).build())
                .clientState(ExoticProcessCore.K_FORMED, ExoticProcessCore.K_STATUS,
                        ExoticProcessCore.K_TEMPERATURE, ExoticProcessCore.K_PRESSURE, ExoticProcessCore.K_RECIPE,
                        ExoticProcessCore.K_HOT, ExoticProcessCore.K_PROGRESS, ExoticProcessCore.K_DURATION,
                        ExoticProcessCore.K_SELECTED, ExoticProcessCore.K_PORTIONS, ExoticProcessCore.K_EXTERNAL,
                        ExoticProcessCore.K_X, ExoticProcessCore.K_Y, ExoticProcessCore.K_DX, ExoticProcessCore.K_DY,
                        ExoticProcessCore.K_COOLING, ExoticProcessCore.K_VENT, ExoticProcessCore.K_COMMANDS,
                        ExoticProcessCore.K_MISSING, ExoticProcessCore.K_LOWEST)
                .io(MachineIo.builder().build()).build();
        if (ExoticProcessCatalog.SALT.equals(type)) builder.recipeMaps(ExoticProcessCatalog.map(type));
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
                .io(MachineIo.builder().itemInputs(MachineFace.TOP).itemOutputs(MachineFace.BOTTOM)
                        .fluidInputs(MachineFace.LEFT).fluidOutputs(MachineFace.RIGHT).build()).build();
    }

    public static RecipeTable table(String type) {
        String title = switch (type) {
            case ExoticProcessCatalog.DIGESTER -> "Pressurized Naquadah Leaching";
            case ExoticProcessCatalog.SALT -> "Dry Fluoride Salt Processing";
            case ExoticProcessCatalog.DEPOSITION -> "Low-pressure Iodide Deposition";
            default -> "Large Process Reactor (" + java.util.Objects.requireNonNull(ReactorTier.of(type)).name() + ")";
        };
        return RecipeTable.machine(ExoticProcessCatalog.map(type)).title(title)
                .gui("ssite:textures/gui/recipes/aod.png")
                .inputItems(2).outputItems(2).minimalInputItems(0)
                .inputFluids(2).outputFluids(2).minimalInputFluids(0).minimalInputs(1)
                .needsOutputs(ReactorTier.of(type) == null).build();
    }
}
