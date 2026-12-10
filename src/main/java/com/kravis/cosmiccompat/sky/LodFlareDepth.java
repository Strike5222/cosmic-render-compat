package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.OculusState;
import net.distant.cosmos.api.universe.render.LodOcclusion;

/**
 * Under a shader pack, Voxy keeps its far-terrain depth in its own buffer, not in Minecraft's depth buffer, so
 * Cosmic's lens flare could not see far terrain in front of a star and drew through hills. This hands Voxy's depth
 * to Cosmic's flare (LodOcclusion). With shaders off Voxy already writes Minecraft's depth, so nothing is handed over.
 * Only loaded when Oculus and Voxy are installed (see CosmicRenderCompat).
 */
public final class LodFlareDepth implements LodOcclusion.Source {
    private final VoxyDepth.Frame voxy = new VoxyDepth.Frame();

    private LodFlareDepth() {
    }

    public static void register() {
        LodOcclusion.setSource(new LodFlareDepth());
    }

    @Override
    public int depthTexture() {
        if (!OculusState.packInUse()) return 0;
        VoxyDepth.read(voxy);
        return voxy.texture;
    }

    // read right after depthTexture() in the same frame
    @Override
    public float clearDepth() {
        return voxy.clearDepth;
    }
}
