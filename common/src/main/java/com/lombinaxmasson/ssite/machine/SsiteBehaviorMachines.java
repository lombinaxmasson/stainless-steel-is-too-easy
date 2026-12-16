package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBehavior;
import com.lombinaxmasson.ssite.machine.runtime.LogisticsBehavior;

/** Creates the behavior for a placed addon machine. */
public final class SsiteBehaviorMachines {
    private SsiteBehaviorMachines() {}

    public static MachineBehavior create(String machineType) {
        var logistics = LogisticsDevice.find(machineType);
        if (logistics != null) return new LogisticsBehavior(logistics);
        if (ReactorInstruments.ID.equals(machineType)) return new ReactorInstruments();
        if (ExoticProcessCatalog.MACHINES.contains(machineType) || ReactorTier.of(machineType) != null)
            return new ExoticProcessBehavior(machineType);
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
        if (tier == null) throw new IllegalArgumentException("Unknown SSITE machine type: " + machineType);
        return new ArgonCrucibleBehavior(new AodConverterCore(tier));
    }
}
