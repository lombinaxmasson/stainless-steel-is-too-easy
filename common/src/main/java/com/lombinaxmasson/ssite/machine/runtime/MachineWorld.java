/* SPDX-License-Identifier: LGPL-3.0-or-later
 * Adapted from GregTech 6 Community Edition cf23824fb676cc66f280537de606e03157b9619d (BehaviorMachineWorld.java).
 */

package com.lombinaxmasson.ssite.machine.runtime;

import gregtech.engine.fluid.CompressedGasReceiver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
//? if >=1.21.1 {
/*import net.neoforged.neoforge.fluids.FluidStack;
*///?} else {
import net.minecraftforge.fluids.FluidStack;
//?}

import java.util.UUID;
import javax.annotation.Nullable;

final class MachineWorld implements WorldAccess {
    private final BlockEntity machine;
    @Nullable private UUID placerId;
    private String placerName = "";

    MachineWorld(BlockEntity machine) {
        this.machine = machine;
    }

    void rememberPlacer(Player player) {
        if (player == null) return;
        placerId = player.getUUID();
        String name = player.getGameProfile().getName();
        placerName = name == null ? "" : name;
        machine.setChanged();
    }

    void writePlacer(CompoundTag tag) {
        if (placerId != null) {
            tag.putString("gt.placer", placerId.toString());
            tag.putString("gt.placer_name", placerName);
        }
    }

    void readPlacer(CompoundTag tag) {
        placerId = null;
        placerName = "";
        if (tag.contains("gt.placer")) {
            try {
                placerId = UUID.fromString(tag.getString("gt.placer"));
                placerName = tag.getString("gt.placer_name");
            } catch (IllegalArgumentException ignored) {
                placerId = null;
            }
        }
    }

    @Override
    public int pushCompressedGas(Direction face, FluidStack stack) {
        Level level = machine.getLevel();
        if (face == null || stack == null || stack.isEmpty() || level == null) return 0;
        BlockPos target = machine.getBlockPos().relative(face);
        if (!level.hasChunkAt(target)) return 0;
        if (!(level.getBlockEntity(target) instanceof CompressedGasReceiver receiver)) return 0;
        return receiver.receiveCompressedGas(face.getOpposite(), stack);
    }
}
