package com.kravis.cosmiccompat.sky;

import me.cortex.voxy.client.core.IGetVoxyRenderSystem;
import me.cortex.voxy.client.core.VoxyRenderSystem;
import me.cortex.voxy.client.core.rendering.Viewport;
import me.cortex.voxy.client.iris.IGetIrisVoxyPipelineData;
import net.irisshaders.iris.Iris;
import org.joml.Matrix4f;

/**
 * Voxy's far-terrain depth under a shader pack. Only loaded when Voxy is installed (see SkyComposite.VOXY_LOADED).
 * The translucent depth buffer starts as a copy of the opaque one and then adds water/glass, so it masks
 * every visible LOD surface.
 */
final class VoxyDepth {
    private VoxyDepth() {
    }

    /** Voxy's depth texture of this frame and the value it holds where there is no LOD terrain. Reused by its owner. */
    static final class Frame {
        /** GL texture id; 0 = no Voxy depth this frame. */
        int texture;
        float clearDepth = 1f;

        void clear() {
            texture = 0;
            clearDepth = 1f;
        }
    }

    /**
     * Fills {@code out} with the matrix that takes a point from Voxy's NDC (its own near/far planes) to the vanilla
     * projection's clip space for this frame: vanilla * inverse(voxy). Both share the view, so this works per pixel.
     * False when Voxy has no viewport yet. {@code zeroToOne[0]} gets the depth mode both use.
     */
    static boolean farToScene(Matrix4f out, boolean[] zeroToOne) {
        VoxyRenderSystem system = IGetVoxyRenderSystem.getNullable();
        if (system == null) return false;
        Viewport<?> viewport = system.getViewport();
        if (viewport == null) return false;
        viewport.projection.invert(out).mulLocal(viewport.vanillaProjection);
        zeroToOne[0] = false;
        if (Iris.getPipelineManager().getPipelineNullable() instanceof IGetIrisVoxyPipelineData access) {
            var data = access.voxy$getPipelineData();
            if (data != null && data.thePipeline != null) zeroToOne[0] = data.thePipeline.properties.isZero2One();
        }
        return true;
    }

    /** Fills {@code out} with this frame's Voxy depth; texture 0 when there is none. */
    static void read(Frame out) {
        out.clear();
        if (!(Iris.getPipelineManager().getPipelineNullable() instanceof IGetIrisVoxyPipelineData access)) return;
        var data = access.voxy$getPipelineData();
        if (data == null || data.thePipeline == null) return;
        var depth = data.thePipeline.fbTranslucent.getDepthTex();
        if (depth == null) return;
        out.texture = depth.id;
        out.clearDepth = data.thePipeline.properties.clearDepth();
    }
}
