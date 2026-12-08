package com.kravis.cosmiccompat.mixin.voxy;

import me.cortex.voxy.client.core.AbstractRenderPipeline;
import me.cortex.voxy.client.core.rendering.Viewport;
import me.cortex.voxy.client.core.rendering.post.FullscreenBlit;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Calls Voxy's protected static depth blit, so VoxyBloomCoverMixin can run it a second time for the bloom layer. */
@Mixin(value = AbstractRenderPipeline.class, remap = false)
public interface VoxyBlitInvoker {
    @Invoker(value = "transformBlitDepth", remap = false)
    static void cosmicRenderCompat$transformBlitDepth(FullscreenBlit blit, int srcDepthTex, int dstFB,
                                                      Viewport<?> viewport, Matrix4f targetTransform) {
        throw new AssertionError();
    }
}
