package com.kravis.cosmiccompat.mixin.voxy.soulshade;

import com.kravis.cosmiccompat.LodBloomCover;
import com.kravis.cosmiccompat.mixin.voxy.VoxyBlitInvoker;
import me.cortex.voxy.client.core.NormalRenderPipeline;
import me.cortex.voxy.client.core.rendering.Viewport;
import me.cortex.voxy.client.core.rendering.post.FullscreenBlit;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Shaders off (Voxy's NormalRenderPipeline): stop the sun/sky bloom from shining through far terrain.
 * See LodBloomCover for the cause and the fix. Under a shader pack Voxy uses IrisVoxyRenderPipeline instead,
 * so this never runs there.
 */
@Mixin(value = NormalRenderPipeline.class, remap = false)
public abstract class VoxyBloomCoverMixin {
    @Redirect(method = "finish", remap = false, at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/client/core/AbstractRenderPipeline;transformBlitDepth(Lme/cortex/voxy/client/core/rendering/post/FullscreenBlit;IILme/cortex/voxy/client/core/rendering/Viewport;Lorg/joml/Matrix4f;)V"))
    private void cosmicRenderCompat$blitAndCoverBloom(FullscreenBlit blit, int srcDepthTex, int dstFB,
                                                      Viewport<?> viewport, Matrix4f targetTransform) {
        boolean changed = LodBloomCover.limitToColour(dstFB);
        VoxyBlitInvoker.cosmicRenderCompat$transformBlitDepth(blit, srcDepthTex, dstFB, viewport, targetTransform);
        if (!changed) return;

        boolean bloomPass = LodBloomCover.bloomLive();
        if (bloomPass) {
            LodBloomCover.saveBlendAndDepth();
            LodBloomCover.routeToBloomAsZero();
            VoxyBlitInvoker.cosmicRenderCompat$transformBlitDepth(blit, srcDepthTex, dstFB, viewport, targetTransform);
        }
        LodBloomCover.restore(bloomPass);
    }
}
