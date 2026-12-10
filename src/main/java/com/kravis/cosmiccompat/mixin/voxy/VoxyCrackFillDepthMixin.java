package com.kravis.cosmiccompat.mixin.voxy;

import com.kravis.cosmiccompat.LodCrackFill;
import me.cortex.voxy.client.core.AbstractRenderPipeline;
import me.cortex.voxy.client.core.rendering.Viewport;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Remembers which depth texture Voxy reads to find vanilla terrain this frame (shaders on and off both pass through
 * initDepthStencil), so the crack fill reads the same picture. See LodCrackFill.
 */
@Mixin(value = AbstractRenderPipeline.class, remap = false)
public abstract class VoxyCrackFillDepthMixin {
    @Inject(method = "initDepthStencil", at = @At("HEAD"), remap = false)
    private void cosmicRenderCompat$captureVanillaDepth(Viewport<?> viewport, int sourceFrameBuffer, int targetFb,
                                                        int srcWidth, int srcHeight, int width, int height,
                                                        CallbackInfo ci) {
        LodCrackFill.captureVanillaDepth(sourceFrameBuffer);
    }
}
