package com.kravis.cosmiccompat.pack;

import com.kravis.cosmiccompat.mixin.oculus.OculusRenderTargetsAccessor;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.targets.RenderTarget;
import net.irisshaders.iris.targets.RenderTargets;

/**
 * The texture that holds the loaded pack's cloud mask (see PackPatches), read at the end of the frame.
 * Oculus ping-pongs each colortex between two textures, but its final pass copies the newest content back into
 * the main texture, so after the final pass the main texture is the one to read. Only call with Oculus present.
 */
public final class PackCloudMask {
    private PackCloudMask() {
    }

    /** GL texture id of the cloud mask, or 0 when the loaded pack has none. */
    public static int texture() {
        int buffer = PackPatches.cloudMaskBuffer();
        if (buffer < 0) return 0;
        WorldRenderingPipeline pipeline = Iris.getPipelineManager().getPipelineNullable();
        if (!(pipeline instanceof IrisRenderingPipeline iris)) return 0;
        RenderTargets targets = ((OculusRenderTargetsAccessor) iris).cosmicRenderCompat$renderTargets();
        RenderTarget target = targets == null ? null : targets.get(buffer);
        return target == null ? 0 : target.getMainTexture();
    }
}
