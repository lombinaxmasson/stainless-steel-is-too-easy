/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition SDK 1.3.0 (781bf1b247bc2508ef81dfd5138d2bae7476150b).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.api.addon.AddonLimits;
import gregtech.api.addon.AuxiliaryEnergy;
import gregtech.api.energy.EnergyInput;
import gregtech.api.energy.EnergyOutput;
import gregtech.api.machine.MachineCasing;
import gregtech.api.machine.MachineFace;
import gregtech.api.machine.MachineIo;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Defines a machine whose inventory, energy and behavior are managed by SSITE.
 * The machine type is the id unchanged; call {@code machineType(...)} when the id is not a valid
 * machine type (for example it contains a slash). Tier is 1 to 255.
 * Energy input defaults to every face except the front. Capacity 0 keeps the rated-input drain.
 * The main input may declare a packet range or {@code anyPacket()}, and it may turn overload off.
 * Generators store their own output without opening a main input. {@code auxiliaryEnergy} is a second buffer the
 * behavior reads by type. It may share a face with the main input when the energy types differ.
 * {@code io} limits item and fluid faces. Leaving it unset keeps every face open.
 * The default GUI geometry (widget sizes and texture atlas coordinates) is exposed by
 * {@link MachineGui}; validation here uses the same fixed widget sizes.
 *
 * @param casing the resolved block casing
 * @param energy the main energy input, or null when the machine declares none
 * @param auxiliary the second energy input, or null
 * @param output the energy output, or null when the machine does not emit
 * @param outputBuffer capacity for generated energy when there is no main input
 * @param blockEntityId the registry path; empty becomes {@code be_<id>}
 * @param guiWidth the gui texture width
 * @param guiHeight the gui texture height
 * @param gui the gui texture path
 * @param energyX the energy gauge x position
 * @param energyY the energy gauge y position
 * @param items item slots
 * @param fluids fluid tanks
 * @param toggles toggles
 * @param progress progress arrow position
 * @param recipeMaps recipe maps the behavior reads
 * @param io item and fluid faces, or null when every face stays open
 * @param gasValve the compressed-gas face, or null
 * @param signalOutput true when an adjacent signal wire may read this machine
 * @param clientState behavior state keys synced to the client
 */
public record MachineDefinition(MachineCasing casing, EnergyInput energy, EnergyInput auxiliary,
                                EnergyOutput output, long outputBuffer, String blockEntityId, int guiWidth, int guiHeight,
                                String gui, int energyX, int energyY, List<ItemSlot> items, List<FluidSlot> fluids,
                                List<Toggle> toggles, Progress progress, List<String> recipeMaps,
                                MachineIo io, MachineFace gasValve, boolean signalOutput,
                                List<String> clientState) {
    private static final Pattern MACHINE_TYPE = Pattern.compile("[a-z0-9_]+");
    private static final Pattern TEXTURE = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+\\.png");
    private static final Pattern RECIPE_MAP = Pattern.compile("[a-z0-9_.]+");
    private static final Pattern BLOCK_ENTITY_PATH = Pattern.compile("[a-z0-9_./-]{1,64}");
    static final Pattern STATE_KEY = Pattern.compile("[a-z0-9_.]{1,64}");
    private static final Pattern TRANSLATION_KEY = Pattern.compile("[a-z0-9_.]+");
    private static final int MIN_GUI_WIDTH = 176;
    // The panel template has its own dimensions, independent of the 256 px widget atlas.
    private static final int MAX_GUI_WIDTH = 320;
    private static final int MIN_GUI_HEIGHT = 166;
    private static final int MAX_GUI_HEIGHT = 512;
    private static final int MAX_ITEM_SLOTS = 54;
    private static final int MAX_FLUID_SLOTS = 8;
    private static final int MAX_TOGGLES = 16;
    private static final int MAX_CLIENT_STATE_KEYS = 32;
    private static final int DEFAULT_ENERGY_X = 8;
    private static final int DEFAULT_ENERGY_Y = 8;
    private static final int DEFAULT_PROGRESS_X = 80;
    private static final int DEFAULT_PROGRESS_Y = 35;

    private static boolean matches(Pattern pattern, String value) {
        return value != null && pattern.matcher(value).matches();
    }

    public MachineDefinition {
        if (casing == null) throw new IllegalArgumentException("Missing casing");
        if (io != null) {
            if (io.hasTarget())
                throw new IllegalArgumentException("Custom machines cannot declare an IO target");
            if (io.itemAutoInput() != null || io.itemAutoOutput() != null
                    || io.fluidAutoInput() != null || io.fluidAutoOutput() != null)
                throw new IllegalArgumentException("Custom machines cannot declare an automatic face");
        }
        String id = casing.id();
        String machineType = casing.machineType() == null ? id : casing.machineType();
        if (!matches(MACHINE_TYPE, machineType))
            throw new IllegalArgumentException("Invalid machine type for " + id + ": " + machineType
                    + (casing.machineType() == null
                            ? "; call machineType(...) when the id is not a valid machine type" : ""));
        int tier = casing.tierSpecified() ? casing.tier() : 1;
        if (tier < 1 || tier > AddonLimits.MAX_TIER)
            throw new IllegalArgumentException("Invalid tier for " + id + ": " + tier);
        boolean generator = energy == null && output != null;
        if (generator ? outputBuffer <= 0 : outputBuffer != 0)
            throw new IllegalArgumentException("Invalid output buffer for " + id + ": " + outputBuffer);
        if (items == null || fluids == null || toggles == null || recipeMaps == null || clientState == null)
            throw new IllegalArgumentException("Missing behavior machine lists for " + id);
        var storedEnergy = energy == null ? null : mainInput(id, energy);
        var storedAuxiliary = AuxiliaryEnergy.validate("Behavior", id, storedEnergy, auxiliary);
        if (blockEntityId == null)
            throw new IllegalArgumentException(
                    "Missing block entity id for " + id + "; pass an empty string to derive one");
        if (!blockEntityId.isEmpty() && !matches(BLOCK_ENTITY_PATH, blockEntityId))
            throw new IllegalArgumentException("Invalid block entity id for " + id + ": " + blockEntityId);
        if (guiWidth < MIN_GUI_WIDTH || guiWidth > MAX_GUI_WIDTH
                || guiHeight < MIN_GUI_HEIGHT || guiHeight > MAX_GUI_HEIGHT)
            throw new IllegalArgumentException("Invalid gui size for " + id + ": "
                    + guiWidth + "x" + guiHeight);
        if (!matches(TEXTURE, gui))
            throw new IllegalArgumentException("Invalid gui texture for " + id + ": " + gui);
        if (progress == null) throw new IllegalArgumentException("Missing progress for " + id);
        var seenMaps = new HashSet<String>();
        var mapNames = new ArrayList<String>();
        for (String name : recipeMaps) {
            if (!matches(RECIPE_MAP, name))
                throw new IllegalArgumentException("Invalid recipe map for " + id + ": " + name);
            if (!seenMaps.add(name))
                throw new IllegalArgumentException("Custom machine '" + id + "' repeats recipe map '" + name + "'");
            mapNames.add(name);
        }
        if (items.size() > MAX_ITEM_SLOTS)
            throw new IllegalArgumentException("Custom machine '" + id + "' has " + items.size()
                    + " item slots; at most " + MAX_ITEM_SLOTS);
        if (fluids.size() > MAX_FLUID_SLOTS)
            throw new IllegalArgumentException("Custom machine '" + id + "' has " + fluids.size()
                    + " fluid slots; at most " + MAX_FLUID_SLOTS);
        if (toggles.size() > MAX_TOGGLES)
            throw new IllegalArgumentException("Custom machine '" + id + "' has " + toggles.size()
                    + " toggles; at most " + MAX_TOGGLES);
        var seenClientKeys = new HashSet<String>();
        var clientKeys = new ArrayList<String>();
        for (String key : clientState) {
            if (!matches(STATE_KEY, key))
                throw new IllegalArgumentException("Invalid client state key for " + id + ": " + key);
            if (!seenClientKeys.add(key))
                throw new IllegalArgumentException("Custom machine '" + id + "' repeats client state '" + key + "'");
            clientKeys.add(key);
        }
        if (clientKeys.size() > MAX_CLIENT_STATE_KEYS)
            throw new IllegalArgumentException("Custom machine '" + id + "' has more than "
                    + MAX_CLIENT_STATE_KEYS + " client state keys");
        for (FluidSlot fluid : fluids) {
            if (fluid.capacity() < 1 || fluid.capacity() > AddonLimits.MAX_CAPACITY)
                throw new IllegalArgumentException("Invalid tank capacity for " + id);
        }
        for (Toggle toggle : toggles) {
            if (!matches(TRANSLATION_KEY, toggle.translationKey()))
                throw new IllegalArgumentException("Invalid toggle key for " + id + ": " + toggle.translationKey());
        }
        var widgets = new ArrayList<Widget>();
        if (storedEnergy != null || output != null)
            widgets.add(new Widget("energy", energyX, energyY, MachineGui.ENERGY_WIDTH, MachineGui.ENERGY_HEIGHT));
        widgets.add(new Widget("progress", progress.x(), progress.y(),
                MachineGui.PROGRESS_WIDTH, MachineGui.PROGRESS_HEIGHT));
        for (int i = 0; i < items.size(); i++) {
            ItemSlot slot = items.get(i);
            if (slot.role() == null) throw new IllegalArgumentException("Missing item role for " + id);
            widgets.add(new Widget("item " + i, slot.x() - 1, slot.y() - 1, MachineGui.SLOT, MachineGui.SLOT));
        }
        for (int i = 0; i < fluids.size(); i++) {
            FluidSlot slot = fluids.get(i);
            if (slot.role() == null) throw new IllegalArgumentException("Missing fluid role for " + id);
            widgets.add(new Widget("fluid " + i, slot.x(), slot.y(), MachineGui.TANK_WIDTH, MachineGui.TANK_HEIGHT));
        }
        for (int i = 0; i < toggles.size(); i++) {
            Toggle toggle = toggles.get(i);
            widgets.add(new Widget("toggle " + i, toggle.x(), toggle.y(), MachineGui.SLOT, MachineGui.SLOT));
        }
        int limitY = guiHeight - MachineGui.PLAYER_INVENTORY_GAP;
        for (Widget widget : widgets) {
            if (widget.x() < 0 || widget.y() < 0 || widget.x() + widget.width() > guiWidth
                    || widget.y() + widget.height() > limitY)
                throw new IllegalArgumentException("Custom machine '" + id + "' places " + widget.name()
                        + " outside the gui");
        }
        for (int i = 0; i < widgets.size(); i++) {
            for (int j = i + 1; j < widgets.size(); j++) {
                if (widgets.get(i).overlaps(widgets.get(j)))
                    throw new IllegalArgumentException("Custom machine '" + id + "' overlaps "
                            + widgets.get(i).name() + " and " + widgets.get(j).name());
            }
        }
        casing = casing.resolve(machineType, true, tier);
        energy = storedEnergy;
        auxiliary = storedAuxiliary;
        items = List.copyOf(items);
        fluids = List.copyOf(fluids);
        toggles = List.copyOf(toggles);
        recipeMaps = List.copyOf(mapNames);
        clientState = List.copyOf(clientKeys);
    }

    /** Registry path. An empty block entity id becomes {@code be_<id>}. */
    public String blockEntityPath() {
        return blockEntityId.isEmpty() ? "be_" + casing.id().replace('/', '_') : blockEntityId;
    }

    public int playerInventoryY() { return guiHeight - MachineGui.PLAYER_INVENTORY_GAP; }

    /** Faces that accept the main energy input. Empty when the machine declares no main input. */
    public Set<MachineFace> energyFaces() {
        return energy == null ? Set.of() : Set.copyOf(energy.faces());
    }

    /** Faces that accept the auxiliary energy input. Empty when the machine declares none. */
    public Set<MachineFace> auxiliaryFaces() {
        return auxiliary == null ? Set.of() : Set.copyOf(auxiliary.faces());
    }

    public long capacity() { return energy == null ? outputBuffer : energy.capacity(); }

    public boolean emitsEnergy() { return output != null; }

    /** Faces that emit the declared output. Empty when the machine does not emit. */
    public Set<MachineFace> outputFaces() {
        return output == null ? Set.of() : Set.copyOf(output.faces());
    }

    /** Item-insert faces. An unset {@code io} is every face. A named {@code io} leaves an unnamed channel closed. */
    public Set<MachineFace> itemInputFaces() { return faces(io == null ? null : io.itemInputs()); }
    /** Item-extract faces. Same default as {@link #itemInputFaces()}. */
    public Set<MachineFace> itemOutputFaces() { return faces(io == null ? null : io.itemOutputs()); }
    /** Fluid-fill faces. Same default as {@link #itemInputFaces()}. */
    public Set<MachineFace> fluidInputFaces() { return faces(io == null ? null : io.fluidInputs()); }
    /** Fluid-drain faces. Same default as {@link #itemInputFaces()}. */
    public Set<MachineFace> fluidOutputFaces() { return faces(io == null ? null : io.fluidOutputs()); }

    private static Set<MachineFace> faces(List<MachineFace> faces) {
        return faces == null ? Set.copyOf(MachineFace.all()) : Set.copyOf(faces);
    }

    public int initialToggles() {
        int bits = 0;
        for (int i = 0; i < toggles.size(); i++) if (toggles.get(i).initiallyOn()) bits |= 1 << i;
        return bits;
    }

    public enum SlotRole { INPUT, OUTPUT, ANY }

    public record ItemSlot(int x, int y, SlotRole role) {}
    public record FluidSlot(int capacity, int x, int y, SlotRole role) {}
    public record Toggle(String translationKey, int x, int y, boolean initiallyOn) {}
    public record Progress(int x, int y) {}

    public static Builder builder(MachineCasing casing) { return new Builder(casing); }

    public static final class Builder {
        private final MachineCasing casing;
        private EnergyInput energy;
        private EnergyInput auxiliary;
        private EnergyOutput output;
        private long outputBuffer;
        private MachineIo io;
        private String blockEntityId = "";
        private int guiWidth = MIN_GUI_WIDTH;
        private int guiHeight = MIN_GUI_HEIGHT;
        private String gui;
        private int energyX = DEFAULT_ENERGY_X;
        private int energyY = DEFAULT_ENERGY_Y;
        private final List<ItemSlot> items = new ArrayList<>();
        private final List<FluidSlot> fluids = new ArrayList<>();
        private final List<Toggle> toggles = new ArrayList<>();
        private Progress progress = new Progress(DEFAULT_PROGRESS_X, DEFAULT_PROGRESS_Y);
        private final List<String> recipeMaps = new ArrayList<>();
        private MachineFace gasValve;
        private boolean signalOutput;
        private final List<String> clientState = new ArrayList<>();

        private Builder(MachineCasing casing) { this.casing = casing; }

        public Builder energy(EnergyInput value) { energy = value; return this; }

        /** Second input. Its buffer is separate from {@link #energy}. The same face needs a different energy type. */
        public Builder auxiliaryEnergy(EnergyInput value) {
            if (value == null) throw new IllegalArgumentException("Missing auxiliary energy");
            auxiliary = value;
            return this;
        }

        public Builder energyOutput(EnergyOutput value) { output = value; return this; }
        public Builder generatedEnergy(EnergyOutput value, long capacity) {
            output = value;
            outputBuffer = capacity;
            return this;
        }
        public Builder io(MachineIo value) { io = value; return this; }
        public Builder blockEntityId(String value) {
            if (value == null) throw new IllegalArgumentException("Missing block entity id; pass an empty string");
            blockEntityId = value;
            return this;
        }
        public Builder gui(String texture) { gui = texture; return this; }
        public Builder guiSize(int width, int height) { guiWidth = width; guiHeight = height; return this; }
        public Builder energyGauge(int x, int y) { energyX = x; energyY = y; return this; }
        public Builder item(int x, int y, SlotRole role) { items.add(new ItemSlot(x, y, role)); return this; }
        public Builder fluid(int capacity, int x, int y, SlotRole role) {
            fluids.add(new FluidSlot(capacity, x, y, role));
            return this;
        }
        public Builder toggle(String translationKey, int x, int y, boolean initiallyOn) {
            toggles.add(new Toggle(translationKey, x, y, initiallyOn));
            return this;
        }
        public Builder progress(int x, int y) { progress = new Progress(x, y); return this; }
        public Builder recipeMaps(String... names) {
            if (names != null) for (String name : names) recipeMaps.add(name);
            return this;
        }

        /** One face accepts compressed gas from {@code pushCompressedGas} and can supply it. Pipes stay closed to that path. */
        public Builder gasValve(MachineFace face) {
            if (face == null) throw new IllegalArgumentException("Missing compressed gas valve");
            gasValve = face;
            return this;
        }

        /** Lets an adjacent signal wire read {@code MachineBehavior.gtSignal}. Default false. */
        public Builder signalOutput(boolean value) {
            signalOutput = value;
            return this;
        }

        /**
         * Behavior state keys to sync to the client. A custom screen or renderer reads them through
         * {@link MachineClientView}. Keys match {@code [a-z0-9_.]{1,64}}. At most 32 keys.
         */
        public Builder clientState(String... keys) {
            if (keys != null) for (String key : keys) clientState.add(key);
            return this;
        }

        public MachineDefinition build() {
            return new MachineDefinition(casing, energy, auxiliary, output, outputBuffer, blockEntityId,
                    guiWidth, guiHeight, gui, energyX, energyY, items, fluids, toggles, progress, recipeMaps, io, gasValve,
                    signalOutput, clientState);
        }
    }

    private static EnergyInput mainInput(String id, EnergyInput energy) {
        if (energy.perTick() < 1 || energy.perTick() > AddonLimits.MAX_PER_TICK)
            throw new IllegalArgumentException("Invalid energy per tick for " + id + ": " + energy.perTick());
        if (energy.anyPacket()) {
            if (!energy.capacitySpecified() || energy.capacity() < 1)
                throw new IllegalArgumentException("Custom machine '" + id + "' energy capacity must be positive");
        } else if (energy.rangeSpecified()
                && (energy.perTick() < energy.rangeMin() || energy.perTick() > energy.rangeMax())) {
            throw new IllegalArgumentException("Custom machine '" + id
                    + "' energy per tick must sit inside the packet range");
        }
        var faces = energy.facesSpecified() ? energy.faces() : MachineFace.exceptFront();
        if (faces.isEmpty())
            throw new IllegalArgumentException("Custom machine '" + id + "' accepts energy on no face");
        return energy.withFaces(faces);
    }

    private record Widget(String name, int x, int y, int width, int height) {
        boolean overlaps(Widget other) {
            return x < other.x + other.width && other.x < x + width
                    && y < other.y + other.height && other.y < y + height;
        }
    }
}
