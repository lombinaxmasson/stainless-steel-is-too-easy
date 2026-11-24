package com.lombinaxmasson.ssite.machine;

import com.lombinaxmasson.ssite.machine.runtime.MachineBlockEntity;
import gregtech.content.blockentity.machine.MultiblockPortBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;

import java.util.List;
import java.util.Map;

/** Shared host adapters for the addon's formed OBJ structures. */
public final class ObjMultiblocks {
    private ObjMultiblocks() {}

    public static boolean isMachine(String type) {
        return LargeAodStructure.tier(type) != null || FluidizedBedCore.MACHINE_TYPE.equals(type)
                || LargeProcessReactorStructure.MACHINE_TYPE.equals(type);
    }

    public static boolean isPart(String name) {
        return name.startsWith("large_aod_") || name.startsWith("fluidized_bed_")
                || LargeProcessReactorStructure.isPart(name);
    }

    public static Map<BlockPos, Block> preview(String type) {
        var tier = LargeAodStructure.tier(type);
        if (tier != null) return LargeAodStructure.preview(tier);
        if (FluidizedBedCore.MACHINE_TYPE.equals(type)) return FluidizedBedStructure.preview();
        if (LargeProcessReactorStructure.MACHINE_TYPE.equals(type)) return LargeProcessReactorStructure.preview();
        return Map.of();
    }

    public static String messagePrefix(String type) {
        if (LargeProcessReactorStructure.MACHINE_TYPE.equals(type)) return "ssite.large_process_reactor";
        return FluidizedBedCore.MACHINE_TYPE.equals(type) ? "ssite.fluidized_bed" : "ssite.aod";
    }

    public static boolean containsToolPosition(MachineBlockEntity machine, BlockPos pos) {
        String type = machine.machineType();
        if (!isMachine(type)) return false;
        BlockPos origin = machine.getBlockPos();
        if (origin.equals(pos)) return true;
        var front = machine.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        return preview(type).keySet().stream().anyMatch(cell ->
                LargeAodStructure.world(origin, front, cell.getX(), cell.getY(), cell.getZ()).equals(pos));
    }

    public static long useMultiblockTool(MachineBlockEntity machine, UseOnContext context, List<Component> messages) {
        String type = machine.machineType();
        return isMachine(type) ? LargeAodBuilding.use(machine, preview(type), messagePrefix(type), context, messages) : 0;
    }

    public static void updatePartDesigns(MachineBlockEntity machine, boolean formed) {
        var level = machine.getLevel();
        String type = machine.machineType();
        if (level == null || level.isClientSide || !isMachine(type)) return;
        BlockPos origin = machine.getBlockPos();
        var front = machine.getBlockState().getValue(HorizontalDirectionalBlock.FACING);
        for (BlockPos cell : preview(type).keySet()) {
            BlockPos target = LargeAodStructure.world(origin, front, cell.getX(), cell.getY(), cell.getZ());
            if (!level.hasChunkAt(target) || !(level.getBlockEntity(target) instanceof MultiblockPortBlockEntity part)
                    || !part.isBoundTo(origin)) continue;
            if (formed) part.applyStructureDesign(LargeAodStructure.FORMED_DESIGN);
            else part.restoreStructureDesign();
        }
    }
}
