package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.sky.SkyComposite;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * After the pack's final pass has written the frame, lay Cosmic's captured sky back over the sky pixels.
 * Does nothing on frames where no sky was captured (no Cosmic sky, or shaders off).
 */
@Mixin(value = IrisRenderingPipeline.class, remap = false)
public abstract class OculusFinalSkyMixin {

    @Inject(method = "finalizeLevelRendering", at = @At("TAIL"), remap = false)
    private void cosmicRenderCompat$compositeCosmicSky(CallbackInfo ci) {
        SkyComposite.renderFog();
        SkyComposite.render();
        SkyComposite.renderWeather();
    }
}
