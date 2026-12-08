package com.kravis.cosmiccompat.sky;

import me.cortex.voxy.client.iris.IGetIrisVoxyPipelineData;
import net.irisshaders.iris.Iris;

/**
 * Voxy's far-terrain depth under a shader pack. Only loaded when Voxy is installed (see SkyComposite).
 * The translucent depth buffer starts as a copy of the opaque one and then adds water/glass, so it masks
 * every visible LOD surface.
 */
final class VoxyDepth {
    private VoxyDepth() {
    }

    /** Fills {@code out} with {texture id, clear depth}; texture id 0 = no Voxy depth this frame. */
    static void read(float[] out) {
        out[0] = 0f;
        out[1] = 1f;
        if (!(Iris.getPipelineManager().getPipelineNullable() instanceof IGetIrisVoxyPipelineData access)) return;
        var data = access.voxy$getPipelineData();
        if (data == null || data.thePipeline == null) return;
        var depth = data.thePipeline.fbTranslucent.getDepthTex();
        if (depth == null) return;
        out[0] = depth.id;
        out[1] = data.thePipeline.properties.clearDepth();
    }
}
