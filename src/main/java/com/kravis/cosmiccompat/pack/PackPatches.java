package com.kravis.cosmiccompat.pack;

import com.kravis.cosmiccompat.CosmicRenderCompat;

/**
 * Small, exact text patches to known shader packs, applied while Oculus reads the pack's files.
 *
 * Why: under a pack, Cosmic's sky is laid over every sky pixel at the end of the frame (SkyComposite). Packs mix
 * their own clouds straight into the colour and keep nothing that says where the clouds are, so the clouds got
 * painted over. Each patch makes one pack also write its cloud coverage into a spare channel; SkyComposite then
 * keeps the pack's clouds and puts Cosmic's sky only behind them.
 *
 * Safety: a patch is applied only when the whole expected text is found exactly once. Any other version of a pack
 * is left untouched, and the sky then works as before (Cosmic sky over the pack's clouds).
 */
public final class PackPatches {
    /** Pack colortex holding the cloud mask, or -1 when the loaded pack has none. */
    private static volatile int cloudMaskBuffer = -1;
    /** Channel of that colortex: 0 = r, 1 = g, 2 = b, 3 = a. */
    private static volatile int cloudMaskChannel;

    // Solas V3.7b, programs/deferred1.glsl: volumetric (vc) and planar (pc) clouds are mixed into the colour here.
    // colortex5.g holds ambient occlusion only until this pass reads it; nothing reads colortex5 afterwards.
    private static final String SOLAS_FILE = "/programs/deferred1.glsl";
    private static final String[] SOLAS_SIGNATURE = {
            "computeVolumetricClouds(vc, atmosphereColor, z0, blueNoiseDither, cloudDepth);",
            "skyColor = fmix(skyColor, pc.rgb, pc.a * pc.a);",
            "color = fmix(color, vc.rgb, vc.a);",
            "/* DRAWBUFFERS:045 */",
    };
    private static final String SOLAS_ANCHOR = "gl_FragData[2].r = cloudDepth;";
    private static final String SOLAS_PATCH = SOLAS_ANCHOR
            + " gl_FragData[2].g = clamp(max(vc.a, pc.a * pc.a), 0.0, 1.0); // Cosmic Render Compat: cloud mask";

    private PackPatches() {
    }

    /** A new pack is being read: forget the old pack's patches. */
    public static void reset() {
        cloudMaskBuffer = -1;
    }

    public static int cloudMaskBuffer() {
        return cloudMaskBuffer;
    }

    public static int cloudMaskChannel() {
        return cloudMaskChannel;
    }

    /** Returns the file text to compile: patched when it is a known pack file, else unchanged. */
    public static String apply(String path, String source) {
        if (source == null || !path.replace('\\', '/').endsWith(SOLAS_FILE)) return source;
        for (String line : SOLAS_SIGNATURE) {
            if (!source.contains(line)) return source;
        }
        int at = source.indexOf(SOLAS_ANCHOR);
        if (at < 0 || source.indexOf(SOLAS_ANCHOR, at + 1) >= 0) return source;

        cloudMaskBuffer = 5;
        cloudMaskChannel = 1;
        CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Solas: cloud mask added (colortex5.g), its clouds stay over Cosmic's sky");
        return source.substring(0, at) + SOLAS_PATCH + source.substring(at + SOLAS_ANCHOR.length());
    }
}
