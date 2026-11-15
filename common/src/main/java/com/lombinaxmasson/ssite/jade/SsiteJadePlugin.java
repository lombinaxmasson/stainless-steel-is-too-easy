package com.lombinaxmasson.ssite.jade;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** Optional Jade integration; loaded only when Jade is present. Not a hard mod dependency. */
@WailaPlugin
public final class SsiteJadePlugin implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(AodJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(FluidizedBedJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(HeatTransportJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(IrradiationReactorJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(AdvancedProcessJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(PowderBedJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(ProcessEnvironmentJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(ChemicalLoopingJadeProvider.INSTANCE, BlockEntity.class);
        registration.registerBlockDataProvider(ExoticProcessJadeProvider.INSTANCE, BlockEntity.class);
    }

    @Override public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(AodJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(FluidizedBedJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(HeatTransportJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(IrradiationReactorJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(AdvancedProcessJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(PowderBedJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(ProcessEnvironmentJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(ChemicalLoopingJadeProvider.INSTANCE, Block.class);
        registration.registerBlockComponent(ExoticProcessJadeProvider.INSTANCE, Block.class);
    }
}
