package com.lombinaxmasson.ssite.client;

import com.lombinaxmasson.ssite.machine.AodTier;
import com.lombinaxmasson.ssite.machine.LargeAodStructure;
import com.lombinaxmasson.ssite.machine.LargeProcessReactorStructure;
import com.lombinaxmasson.ssite.machine.VarFurnaceCore;
import com.lombinaxmasson.ssite.machine.FluidizedBedCore;
import com.lombinaxmasson.ssite.machine.IrradiationReactorCore;
import com.lombinaxmasson.ssite.machine.ChemicalLoopingCore;
import com.lombinaxmasson.ssite.machine.WindTurbineCore;
import com.lombinaxmasson.ssite.machine.runtime.MachineClientView;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;

/** Culling boxes for the OBJ furnaces, which are drawn far outside their controller cell. */
public final class MachineRenderBounds {
    private MachineRenderBounds() {}

    /** Null when this block entity is not one of the addon's OBJ machines. */
    @Nullable
    public static AABB of(BlockEntity entity, @Nullable BlockPos at) {
        if (!(entity instanceof MachineClientView view)) return null;
        BlockPos pos = at == null ? entity.getBlockPos() : at;
        String type = view.machineType();
        if (WindTurbineCore.MACHINE_TYPE.equals(type)) {
            if (!view.getBoolean(WindTurbineCore.K_ROTOR)) return new AABB(pos);
            return WindTurbineRenderer.bounds(pos, entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        }
        if (FluidizedBedCore.MACHINE_TYPE.equals(type)) return new AABB(pos).inflate(10.0D);
        if (ChemicalLoopingCore.isMachine(type)) return new AABB(pos).inflate(4.0D);
        if (IrradiationReactorCore.MACHINE_TYPE.equals(type)) {
            if (!view.getBoolean(IrradiationReactorCore.K_FORMED)) return new AABB(pos);
            return IrradiationReactorRenderer.bounds(pos, entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        }
        if (LargeProcessReactorStructure.MACHINE_TYPE.equals(type)) {
            if (!view.getBoolean("structure.formed")) return new AABB(pos);
            return LargeProcessReactorRenderer.bounds(pos, entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING));
        }
        if (LargeAodStructure.tier(type) != null) return new AABB(pos).inflate(5.0D);
        if (AodTier.byMachineType(type) != null || VarFurnaceCore.MACHINE_TYPE.equals(type))
            return new AABB(pos).inflate(2.0D);
        return null;
    }
}
