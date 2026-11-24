/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition (cf23824fb676cc66f280537de606e03157b9619d).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.ObjMultiblocks;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import gregtech.api.addon.platform.BoundPart;
import gregtech.api.addon.platform.EnergyPart;
import gregtech.api.addon.platform.PartBehavior;
import gregtech.api.addon.platform.PartContext;
import gregtech.api.addon.platform.StructureCell;
import gregtech.api.addon.platform.StructureProblem;
import gregtech.api.energy.EnergyOutput;
import gregtech.api.multiblock.StructureLayout;
import gregtech.api.multiblock.StructureRole;
import gregtech.content.blockentity.machine.AddonEnergyPartBlockEntity;
import gregtech.content.blockentity.machine.AddonFunctionalPartBlockEntity;
import gregtech.content.blockentity.machine.FunctionalPartRuntime;
import gregtech.content.blockentity.machine.MultiblockPortBlockEntity;
import gregtech.content.multiblock.LargeMachineLayouts;
import gregtech.content.registry.MultiblockRegistration;
import gregtech.engine.multiblock.ControllerBinding;
import gregtech.engine.multiblock.ControllerDeclaration;
import gregtech.engine.multiblock.MultiblockLayout;
import gregtech.engine.multiblock.PartBindings;
import gregtech.engine.multiblock.tracking.Aggregate;
import gregtech.engine.multiblock.tracking.CompiledPattern;
import gregtech.engine.multiblock.tracking.Footprint;
import gregtech.engine.multiblock.tracking.LayoutStructures;
import gregtech.engine.multiblock.tracking.PatternMatch;
import gregtech.engine.multiblock.tracking.StructureClaims;
import gregtech.engine.multiblock.tracking.StructureConstraints;
import gregtech.engine.multiblock.tracking.StructureDefinition;
import gregtech.engine.multiblock.tracking.StructureDiagnostic;
import gregtech.engine.multiblock.tracking.StructureTracker;
import gregtech.engine.multiblock.tracking.StructureTracking;
import gregtech.engine.multiblock.tracking.TrackedMultiblock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Owns the controller's claims and the snapshots exposed to addon callbacks. */
public final class MachineStructure implements StructureAccess {
    private static final Set<String> CONTROLLERS = SsiteMachines.controllerLayouts().stream()
            .map(StructureLayout::name).collect(Collectors.toUnmodifiableSet());

    public static boolean hasLayout(MachineDefinition definition) {
        return CONTROLLERS.contains(definition.casing().machineType());
    }

    public static <B extends Block, H extends Supplier<B>> H registerController(
            MachineDefinition definition, Supplier<B> factory, BiFunction<String, Supplier<B>, H> register) {
        String path = definition.casing().id();
        if (!hasLayout(definition)) return register.apply(path, factory);
        String layout = definition.casing().machineType();
        var binding = new ControllerBinding<>(layout,
                ResourceLocation.fromNamespaceAndPath(SsiteAddon.MOD_ID, definition.blockEntityPath()),
                MachineControllerBlockEntity.class, MachineStructure::createDefinition,
                () -> LargeMachineLayouts.layout(layout));
        return MultiblockRegistration.register(
                ControllerDeclaration.multiblock(SsiteAddon.MOD_ID, path, factory, binding), register);
    }

    static LargeMachineLayouts.Layout trackedLayout(MachineControllerBlockEntity machine) {
        return MultiblockRegistration.layout(machine);
    }

    static StructureDefinition.Declarative createDefinition(MachineControllerBlockEntity machine) {
        return new LayoutDefinition(machine);
    }

    private final MachineBlockEntity machine;
    private final PartBindings<BlockPos, MultiblockLayout.Role> bindings = new PartBindings<>();
    private boolean formed;
    private List<EnergyPart> energyParts = List.of();
    private List<BoundPart> parts = List.of();
    private List<StructureCell> cells = List.of();
    private Map<String, Integer> repeatCounts = Map.of();

    MachineStructure(MachineBlockEntity machine) {
        this.machine = machine;
    }

    @Override
    public boolean formed() {
        return formed;
    }

    @Override
    public List<EnergyPart> energyParts() {
        return formed ? energyParts : List.of();
    }

    @Override
    public List<BoundPart> parts() {
        return formed ? parts : List.of();
    }

    @Override
    public List<StructureCell> cells() {
        return formed ? cells : List.of();
    }

    @Override
    public int repeats(String key) {
        return formed && key != null ? repeatCounts.getOrDefault(key, 0) : 0;
    }

    @Override
    public boolean conditionsMet() {
        for (EnergyPart part : energyParts()) if (part.condition() && !part.satisfied()) return false;
        return true;
    }

    @Override
    public List<StructureProblem> diagnose() {
        return machine instanceof MachineControllerBlockEntity controller
                ? StructureDiagnostic.inspect(controller) : List.of();
    }

    @Nullable
    EnergyPartView boundEnergyPart(String name) {
        if (!formed || name == null) return null;
        for (EnergyPart part : energyParts)
            if (part instanceof EnergyPartView view && view.name().equals(name)) return view;
        return null;
    }

    void setFormed(boolean value) {
        formed = value;
        if (!value) clearSnapshots();
        ObjMultiblocks.updatePartDesigns(machine, value);
    }

    boolean apply(PatternMatch match) {
        Level level = machine.getLevel();
        if (level == null || machine.isRemoved()) {
            bindings.clear(this::releasePart);
            return false;
        }

        List<PatternMatch.FixedCell> fixedCells = match.fixedCells();
        List<LargeMachineLayouts.Placed> repeatedCells = match.repeatPlaced();
        var matchedParts = new LinkedHashMap<BlockPos, MultiblockLayout.Role>();
        for (var fixed : fixedCells) addMatchedPart(matchedParts, fixed.pos(), fixed.cell());
        for (var repeated : repeatedCells) addMatchedPart(matchedParts, repeated.pos(), repeated.cell());

        BlockPos owner = machine.getBlockPos();
        var claimed = StructureClaims.update(
                machine,
                bindings,
                matchedParts,
                pos -> level.getBlockEntity(pos) instanceof MultiblockPortBlockEntity part && part.canBind(owner),
                (pos, role) -> ((MultiblockPortBlockEntity) level.getBlockEntity(pos)).bind(owner, role),
                this::releasePart);
        if (claimed == StructureClaims.Result.FAILED) return false;

        var foundEnergy = new ArrayList<EnergyPart>();
        var foundParts = new ArrayList<BoundPart>();
        for (BlockPos pos : matchedParts.keySet()) {
            var occupant = level.getBlockEntity(pos);
            if (occupant instanceof AddonEnergyPartBlockEntity energy) {
                foundEnergy.add(new EnergyPartView(energy));
                foundParts.add(new BoundView(energy, energy, energy.function()));
            } else if (occupant instanceof AddonFunctionalPartBlockEntity functional) {
                foundParts.add(new BoundView(functional, null, functional.function()));
            }
        }
        energyParts = List.copyOf(foundEnergy);
        parts = List.copyOf(foundParts);
        repeatCounts = Map.copyOf(match.counts());
        var snapshot = new ArrayList<StructureCell>(fixedCells.size() + repeatedCells.size());
        for (var fixed : fixedCells) snapshot.add(snapshotCell(level, fixed.pos(), fixed.cell()));
        for (var repeated : repeatedCells) snapshot.add(snapshotCell(level, repeated.pos(), repeated.cell()));
        cells = List.copyOf(snapshot);
        return true;
    }

    /** Keep recognized parts bound while a player is still building the structure. */
    void applyIncomplete(PatternMatch match) {
        if (machine.getLevel() == null || machine.isRemoved()) return;
        StructureClaims.bindMatched(machine, bindings, match, false, this::releasePart);
    }

    void releaseClaims() {
        bindings.clear(this::releasePart);
        StructureClaims.cleared(machine);
        clearSnapshots();
    }

    void onRemoved() {
        if (machine instanceof MachineControllerBlockEntity controller) {
            if (!StructureTracking.unloading(controller)) bindings.clear(this::releasePart);
            StructureTracking.onRemoved(controller);
        }
        formed = false;
        clearSnapshots();
    }

    private static void addMatchedPart(
            Map<BlockPos, MultiblockLayout.Role> parts, BlockPos pos, LargeMachineLayouts.Cell cell) {
        if (cell.role() != MultiblockLayout.Role.AIR && !cell.plainBlock()) parts.put(pos, cell.role());
    }

    private static StructureCell snapshotCell(Level level, BlockPos pos, LargeMachineLayouts.Cell cell) {
        return new StructureCell(pos, StructureRole.valueOf(cell.role().name()), level.getBlockState(pos));
    }

    private void clearSnapshots() {
        energyParts = List.of();
        parts = List.of();
        cells = List.of();
        repeatCounts = Map.of();
    }

    private void releasePart(BlockPos pos) {
        Level level = machine.getLevel();
        if (level != null
                && level.hasChunkAt(pos)
                && level.getBlockEntity(pos) instanceof MultiblockPortBlockEntity part)
            part.release(machine.getBlockPos());
    }

    final class EnergyPartView implements EnergyPart {
        private final AddonEnergyPartBlockEntity part;

        private EnergyPartView(AddonEnergyPartBlockEntity part) {
            this.part = part;
        }

        @Override
        public BlockPos pos() {
            return part.getBlockPos();
        }

        @Override
        public String name() {
            return part.path();
        }

        @Override
        public long stored() {
            return part.stored();
        }

        @Override
        public long capacity() {
            return part.capacity();
        }

        @Override
        public long charge(long amount) {
            return part.isBoundTo(machine.getBlockPos()) ? part.charge(amount) : 0;
        }

        @Override
        public void setOutput(long size, long amount) {
            if (!part.isBoundTo(machine.getBlockPos()))
                throw new IllegalStateException("Energy part is not bound to this machine");
            part.setOutput(size, amount);
        }

        @Override
        public void stop() {
            if (part.isBoundTo(machine.getBlockPos())) part.stop();
        }

        @Override
        public boolean condition() {
            return part.condition();
        }

        @Override
        public boolean satisfied() {
            return part.satisfied();
        }

        boolean controllerInput() {
            return output() != null && part.declaration().energyInput() != null;
        }

        @Nullable
        EnergyOutput output() {
            return part.declaration().energy();
        }

        String outputType() {
            return part.outputType();
        }
    }

    private final class BoundView implements BoundPart {
        private final MultiblockPortBlockEntity port;

        @Nullable
        private final AddonEnergyPartBlockEntity energy;

        @Nullable
        private final FunctionalPartRuntime function;

        private BoundView(
                MultiblockPortBlockEntity port,
                @Nullable AddonEnergyPartBlockEntity energy,
                @Nullable FunctionalPartRuntime function) {
            this.port = port;
            this.energy = energy;
            this.function = function;
        }

        private boolean live() {
            return !port.isRemoved() && port.isBoundTo(machine.getBlockPos());
        }

        @Override
        public BlockPos pos() {
            return port.getBlockPos();
        }

        @Override
        public String name() {
            if (energy != null) return energy.path();
            return port instanceof AddonFunctionalPartBlockEntity functional ? functional.name() : "";
        }

        @Override
        public EnergyPart energy() {
            return energy != null && live() ? new EnergyPartView(energy) : null;
        }

        @Override
        public PartBehavior behavior() {
            return live() && function != null ? function.behavior() : null;
        }

        @Override
        public PartContext context() {
            return behavior() == null ? null : function.context();
        }

        @Override
        public int slots() {
            return live() && function != null ? function.slotCount() : 0;
        }

        @Override
        public ItemStack item(int slot) {
            return live() && function != null ? function.item(slot) : ItemStack.EMPTY;
        }
    }

    private static final class LayoutDefinition implements StructureDefinition.Declarative {
        private final MachineControllerBlockEntity machine;

        private LayoutDefinition(MachineControllerBlockEntity machine) {
            this.machine = machine;
        }

        @Override
        public StructureDefinition.ClaimPolicy claimPolicy() {
            return StructureDefinition.ClaimPolicy.ATOMIC;
        }

        @Override
        public CompiledPattern compile(Direction front) {
            return CompiledPattern.compile(machine, trackedLayout(machine), front, aggregates());
        }

        @Override
        public List<Aggregate> aggregates() {
            var value = trackedLayout(machine);
            return value == null ? List.of() : StructureConstraints.compile(value.constraints());
        }

        @Override
        public boolean tightenWatch() {
            LargeMachineLayouts.Layout value = trackedLayout(machine);
            return value != null && !value.repeats().isEmpty();
        }

        @Override
        public boolean usesTags() {
            LargeMachineLayouts.Layout value = trackedLayout(machine);
            if (value == null) return false;
            if (tags(value.cells())) return true;
            for (LargeMachineLayouts.Repeat repeat : value.repeats()) if (tags(repeat.cells())) return true;
            return false;
        }

        @Override
        public String overlayMachine() {
            return machine.machineType();
        }

        private static boolean tags(List<LargeMachineLayouts.Cell> cells) {
            for (LargeMachineLayouts.Cell cell : cells) {
                for (var choice : cell.alternatives())
                    if (choice.plain() != null && choice.plain().contains("#")) return true;
                String plain = cell.plain();
                if (plain == null) continue;
                if (plain.startsWith("#")) return true;
                if (plain.startsWith("anyfluid") && plain.indexOf('#') >= 0) return true;
            }
            return false;
        }

        @Override
        public Footprint watchFootprint(TrackedMultiblock ignored) {
            LargeMachineLayouts.Layout value = trackedLayout(machine);
            var entity = machine.trackedEntity();
            if (value == null)
                return new Footprint.Builder()
                        .addController(entity.getBlockPos())
                        .build();
            StructureTracker tracker = StructureTracking.tracker(entity);
            int[] matched = tracker == null ? null : tracker.matchedLayers();
            return LayoutStructures.of(value, entity.getBlockPos(), LayoutStructures.facing(entity), matched, true);
        }

        @Override
        public Footprint declaredFootprint(TrackedMultiblock ignored) {
            return LayoutStructures.declared(trackedLayout(machine), machine.trackedEntity());
        }
    }
}
