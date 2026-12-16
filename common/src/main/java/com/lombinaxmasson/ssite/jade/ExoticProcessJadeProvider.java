package com.lombinaxmasson.ssite.jade;

import com.lombinaxmasson.ssite.machine.ExoticProcessCore;
import com.lombinaxmasson.ssite.machine.ExoticProcessCatalog;
import com.lombinaxmasson.ssite.machine.ExoticProcessEngine;
import com.lombinaxmasson.ssite.machine.ReactorTier;
import com.lombinaxmasson.ssite.machine.runtime.MachineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/** Reports the server's actual process conditions and batch pause reason. */
public enum ExoticProcessJadeProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = ResourceLocation.tryBuild("ssite", "exotic_process");
    private static final String DATA = "ssite_exotic_process";

    @Override public ResourceLocation getUid() { return UID; }

    @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof MachineBlockEntity machine)
                || (!ExoticProcessCatalog.MACHINES.contains(machine.machineType())
                    && ReactorTier.of(machine.machineType()) == null)) return;
        var state = machine.state();
        CompoundTag data = new CompoundTag();
        data.putString("type", machine.machineType());
        var recipe = ExoticProcessCatalog.recipe((int) state.getLong(ExoticProcessCore.K_RECIPE));
        if (recipe != null) data.putString("process", recipe.machine());
        data.putLong("status", state.getLong(ExoticProcessCore.K_STATUS));
        data.putLong("temperature", state.getLong(ExoticProcessCore.K_TEMPERATURE));
        data.putBoolean("external", state.getBoolean(ExoticProcessCore.K_EXTERNAL));
        data.putLong("x", state.getLong(ExoticProcessCore.K_X));
        data.putLong("hot", state.getLong(ExoticProcessCore.K_HOT));
        data.putLong("pressure", state.getLong(ExoticProcessCore.K_PRESSURE));
        data.putLong("progress", state.getLong(ExoticProcessCore.K_PROGRESS));
        data.putLong("duration", state.getLong(ExoticProcessCore.K_DURATION));
        tag.put(DATA, data);
    }

    @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData().getCompound(DATA);
        if (data.isEmpty()) return;
        long status = data.getLong("status");
        String type = data.getString("type");
        boolean large = ReactorTier.of(type) != null;
        String process = large ? data.getString("process") : type;
        tooltip.add(Component.translatable("ssite.exotic.status." + status)
                .withStyle(status == ExoticProcessEngine.WORKING ? ChatFormatting.GREEN
                        : status == ExoticProcessEngine.OUTPUT || status == ExoticProcessEngine.INVALID
                        ? ChatFormatting.RED : ChatFormatting.YELLOW));
        if (ExoticProcessCatalog.DEPOSITION.equals(process)) {
            tooltip.add(Component.translatable("jade.ssite.exotic.zones",
                    data.getLong("temperature"), data.getLong("hot")));
            tooltip.add(Component.translatable("jade.ssite.exotic.vacuum", data.getLong("pressure")));
        } else {
            tooltip.add(Component.translatable("jade.ssite.exotic.temperature", data.getBoolean("external")
                    ? String.format(java.util.Locale.ROOT, "%.2f", 200 + data.getLong("x") * 0.05)
                    : Long.toString(data.getLong("temperature"))));
            if (large || ExoticProcessCatalog.DIGESTER.equals(process)) {
                tooltip.add(Component.translatable("jade.ssite.exotic.pressure", data.getLong("pressure") / 1000.0));
            }
        }
        tooltip.add(Component.translatable(data.getLong("duration") == ExoticProcessCatalog.CONTROL_POINTS
                        ? "jade.ssite.exotic.control" : "jade.ssite.exotic.progress",
                data.getLong("progress"), data.getLong("duration")));
        tooltip.add(Component.translatable(large ? "ssite.large_process_reactor.ports" : "ssite.exotic.ports")
                .withStyle(ChatFormatting.GRAY));
    }
}
