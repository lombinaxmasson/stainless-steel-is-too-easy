package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineDefinition;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyType;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;

import java.util.Locale;

/** Pipe accessories use the same left inlet and right outlet as the process machines. */
public enum LogisticsDevice {
    BATCH_DIVERTER("StainlessSteel", 2, 1000, 0, 0),
    METERING_PUMP_BRONZE("Bronze", 1, 50, 32, 0),
    METERING_PUMP_STAINLESS_STEEL("StainlessSteel", 2, 250, 64, 0),
    METERING_PUMP_TITANIUM("Titanium", 3, 1000, 128, 0),
    LEVEL_VALVE("StainlessSteel", 2, 1000, 0, 0),
    PROCESS_BUFFER_SMALL("Steel", 1, 1000, 0, 4000),
    PROCESS_BUFFER_MEDIUM("StainlessSteel", 2, 1000, 0, 16000),
    PROCESS_BUFFER_LARGE("Titanium", 3, 1000, 0, 64000),
    PROCESS_INTERLOCK("Steel", 2, 0, 0, 0);

    private final String material;
    private final int tier;
    public final String id;
    public final int rate, power, capacity;

    LogisticsDevice(String material, int tier, int rate, int power, int capacity) {
        this.material = material;
        this.tier = tier;
        this.rate = rate;
        this.power = power;
        this.capacity = capacity;
        id = name().toLowerCase(Locale.ROOT);
    }

    public static LogisticsDevice find(String id) {
        for (var device : values()) if (device.id.equals(id)) return device;
        return null;
    }

    public boolean pump() { return power > 0; }
    public boolean buffer() { return capacity > 0; }
    public int quantum() { return this == METERING_PUMP_BRONZE ? 10 : 1; }
    public String family() { return pump() ? "pump" : buffer() ? "buffer" : id; }

    public MachineDefinition definition() {
        var builder = MachineDefinition.builder(MachineCasing.builder(id, material).machineType(id).tier(tier).build())
                .gui("ssite:textures/gui/aod_converter.png").guiSize(232, 236).energyGauge(209, 96);
        if (this == PROCESS_INTERLOCK) return builder.signalOutput(true).build();
        if (pump()) {
            var type = this == METERING_PUMP_TITANIUM ? EnergyType.EU : EnergyType.RU;
            builder.energy(EnergyInput.builder(type, power).range(1, power).capacity(power)
                    .faces(MachineFace.BOTTOM).build());
        }
        var ports = MachineIo.builder();
        if (buffer()) {
            ports.fluidInputs(MachineFace.LEFT, MachineFace.TOP).fluidOutputs(MachineFace.BOTTOM, MachineFace.RIGHT);
        } else {
            ports.fluidInputs(MachineFace.LEFT);
            if (this == BATCH_DIVERTER) ports.fluidOutputs(MachineFace.TOP, MachineFace.RIGHT);
            else ports.fluidOutputs(MachineFace.RIGHT);
        }
        return builder.io(ports.build()).fluid(buffer() ? capacity : rate, 205, 38,
                buffer() ? MachineDefinition.SlotRole.ANY : MachineDefinition.SlotRole.INPUT).build();
    }
}
