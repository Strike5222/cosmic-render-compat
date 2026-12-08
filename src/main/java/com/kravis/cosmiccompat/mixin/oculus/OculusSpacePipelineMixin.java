package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.SpaceDimensions;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.VanillaRenderingPipeline;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * In Cosmic's space dimensions Cosmic draws everything itself, so Oculus gets its no-shader pipeline there
 * instead of building the pack. Shaders stay switched on and come back on landing.
 */
@Mixin(value = Iris.class, remap = false)
public abstract class OculusSpacePipelineMixin {

    @Inject(method = "createPipeline", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$noPackInSpace(NamespacedId dimension, CallbackInfoReturnable<WorldRenderingPipeline> cir) {
        if (!SpaceDimensions.isSpace(dimension.getNamespace(), dimension.getName())) return;
        CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] {}:{} is Cosmic space: Cosmic renders it, shader pack paused",
                dimension.getNamespace(), dimension.getName());
        cir.setReturnValue(new VanillaRenderingPipeline());
    }
}
