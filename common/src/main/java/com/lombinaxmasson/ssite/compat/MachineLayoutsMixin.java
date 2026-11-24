package com.lombinaxmasson.ssite.compat;

import com.lombinaxmasson.ssite.SsiteAddon;
import com.lombinaxmasson.ssite.machine.SsiteMachines;
import gregtech.api.multiblock.StructureLayout;
import gregtech.content.multiblock.SharedLargeMachineLayouts;
import gregtech.engine.addon.AddonMachines;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;

/** Publishes locally registered controllers' layouts after the host resolves its part names. */
@Mixin(value = AddonMachines.class, remap = false)
public abstract class MachineLayoutsMixin {
    @Invoker("cells")
    private static SharedLargeMachineLayouts.Layout ssite$resolveLayout(String addonId, StructureLayout layout) {
        throw new AssertionError();
    }

    @Inject(method = "install", at = @At(value = "INVOKE",
            target = "Lgregtech/content/multiblock/SharedLargeMachineLayouts;freeze()V"))
    private static void ssite$addControllerLayouts(Set<String> reservedMachineNames, Set<String> knownRecipeMaps,
                                                    CallbackInfo ci) {
        for (var layout : SsiteMachines.controllerLayouts())
            SharedLargeMachineLayouts.add(layout.name(), ssite$resolveLayout(SsiteAddon.MOD_ID, layout));
    }
}
