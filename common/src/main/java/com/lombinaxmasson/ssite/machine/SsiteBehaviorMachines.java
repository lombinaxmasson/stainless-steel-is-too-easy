package com.lombinaxmasson.ssite.machine;

import gregtech.api.addon.platform.BehaviorMachineContributor;
import gregtech.api.addon.platform.MachineBehavior;
import com.lombinaxmasson.ssite.SsiteAddon;

import java.util.LinkedHashSet;
import java.util.Set;

/** Creates the behavior for a placed addon machine; platform classes hold the loader-specific fluid stacks. */
public final class SsiteBehaviorMachines implements BehaviorMachineContributor {
    @Override
    public String addonId() {
        return SsiteAddon.MOD_ID;
    }

    @Override
    public Set<String> machineTypes() {
        Set<String> types = new LinkedHashSet<>();
        for (AodTier tier : AodTier.values()) { types.add(tier.machineType()); types.add(tier.largeMachineType()); }
        types.add(VarFurnaceCore.MACHINE_TYPE);
        types.add(FluidizedBedCore.MACHINE_TYPE);
        types.add(IrradiationReactorCore.MACHINE_TYPE);
        types.add(PowderManufacturingMachines.MACHINE_TYPE);
        types.add(FiberOpticMachines.PROBE_TYPE);
        types.add(IonImplanterCore.MACHINE_TYPE);
        types.add(ElectronBeamCore.MACHINE_TYPE);
        types.add(ProcessEnvironmentMachines.CONTROLLER);
        types.add(ProcessEnvironmentMachines.VENT);
        types.add(ProcessEnvironmentMachines.THERMOSTAT);
        types.add(HeatTransportMachines.DUCT);
        types.add(HeatTransportMachines.PLATE);
        types.add(GasFieldExtractorCore.MACHINE_TYPE);
        types.add(CoalGasifierCore.MACHINE_TYPE);
        types.addAll(ExoticProcessCatalog.MACHINES);
        types.add(FuelReactorCore.MACHINE_TYPE);
        types.add(AirReactorCore.MACHINE_TYPE);
        types.add(WindTurbineCore.MACHINE_TYPE);
        return types;
    }

    @Override
    public MachineBehavior create(String machineType) {
        if (ExoticProcessCatalog.MACHINES.contains(machineType)) return new ExoticProcessBehavior(machineType);
        if (FluidizedBedCore.MACHINE_TYPE.equals(machineType)) return new FluidizedBedBehavior();
        if (IrradiationReactorCore.MACHINE_TYPE.equals(machineType)) return new IrradiationReactorBehavior();
        if (PowderManufacturingMachines.MACHINE_TYPE.equals(machineType)) return new PowderBedBehavior();
        if (FiberOpticMachines.PROBE_TYPE.equals(machineType)) return new FiberProbeBehavior();
        if (IonImplanterCore.MACHINE_TYPE.equals(machineType)) return new IonImplanterBehavior();
        if (ElectronBeamCore.MACHINE_TYPE.equals(machineType)) return new ElectronBeamBehavior();
        if (ProcessEnvironmentMachines.CONTROLLER.equals(machineType)) return new CleanroomControllerBehavior();
        if (ProcessEnvironmentMachines.VENT.equals(machineType)) return new CleanroomVentBehavior();
        if (ProcessEnvironmentMachines.THERMOSTAT.equals(machineType)) return new CleanroomThermostatBehavior();
        if (GasFieldExtractorCore.MACHINE_TYPE.equals(machineType)) return new GasFieldExtractorBehavior();
        if (CoalGasifierCore.MACHINE_TYPE.equals(machineType)) return new CoalGasifierBehavior();
        if (FuelReactorCore.MACHINE_TYPE.equals(machineType)) return new FuelReactorBehavior();
        if (AirReactorCore.MACHINE_TYPE.equals(machineType)) return new AirReactorBehavior();
        if (WindTurbineCore.MACHINE_TYPE.equals(machineType)) return new WindTurbineBehavior();
        if (HeatTransportMachines.isMachine(machineType)) return new HeatTransportBehavior();
        AodTier large = LargeAodStructure.tier(machineType);
        if (large != null) return new ArgonCrucibleBehavior(new LargeAodCore(large));
        if (VarFurnaceCore.MACHINE_TYPE.equals(machineType)) return new ArgonCrucibleBehavior(VarFurnaceCore.INSTANCE);
        AodTier tier = AodTier.byMachineType(machineType);
        if (tier == null) throw new IllegalArgumentException("Unknown AOD machine type: " + machineType);
        return new ArgonCrucibleBehavior(new AodConverterCore(tier));
    }
}
