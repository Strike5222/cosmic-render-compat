package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.PackCompile;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Marks the window in which Oculus compiles a pack: from `new IrisRenderingPipeline(...)` until createPipeline
 * returns (a failed build is caught inside createPipeline, so RETURN is always reached).
 */
@Mixin(value = Iris.class, remap = false)
public abstract class OculusPackCompileMixin {

    @Inject(method = "createPipeline", at = @At(value = "NEW", target = "net/irisshaders/iris/pipeline/IrisRenderingPipeline"), remap = false)
    private static void cosmicRenderCompat$beginPackCompile(NamespacedId dimension, CallbackInfoReturnable<WorldRenderingPipeline> cir) {
        PackCompile.set(true);
    }

    @Inject(method = "createPipeline", at = @At("RETURN"), remap = false)
    private static void cosmicRenderCompat$endPackCompile(NamespacedId dimension, CallbackInfoReturnable<WorldRenderingPipeline> cir) {
        PackCompile.set(false);
    }
}
