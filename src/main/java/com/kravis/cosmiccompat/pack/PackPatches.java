package com.kravis.cosmiccompat.pack;

import com.kravis.cosmiccompat.CosmicRenderCompat;

/**
 * Small, exact text patches to known shader packs, applied while Oculus reads the pack's files.
 *
 * Why: under a pack, Cosmic's sky (and on Cosmic planets its terrain fog) is laid over the finished frame
 * (SkyComposite), and the pack knows nothing about Cosmic. Each patch makes one pack cooperate:
 * - cloud mask: the pack writes its cloud coverage into a spare channel, so its clouds stay in front of Cosmic's sky;
 * - fog: the pack skips its own air fog where Cosmic draws the terrain fog (uniform cosmicTerrainFog, see
 *   CosmicPackUniforms), so the land fades into Cosmic's sky colour instead of the pack's Earth haze;
 * - light colour: the pack's sunlight is tinted by the colour of Cosmic's star (uniform cosmicSunTint).
 *
 * Safety: a patch is applied only when its whole expected text is found, the anchor exactly once. Any other version
 * of a pack is left untouched, and that part then works as before.
 */
public final class PackPatches {
    /** Pack colortex holding the cloud mask, or -1 when the loaded pack has none. */
    private static volatile int cloudMaskBuffer = -1;
    /** Channel of that colortex: 0 = r, 1 = g, 2 = b, 3 = a. */
    private static volatile int cloudMaskChannel;

    private record FilePatch(String pack, String what, String file, String[] signature, String anchor, String replacement) {
    }

    private static final FilePatch[] PATCHES = {
            // Solas V3.7b, programs/deferred1.glsl: volumetric (vc) and planar (pc) clouds are mixed into the colour
            // here. colortex5.g holds ambient occlusion only until this pass reads it; nothing reads colortex5 later.
            new FilePatch("Solas", "cloud mask (colortex5.g)", "/programs/deferred1.glsl",
                    new String[]{
                            "computeVolumetricClouds(vc, atmosphereColor, z0, blueNoiseDither, cloudDepth);",
                            "skyColor = fmix(skyColor, pc.rgb, pc.a * pc.a);",
                            "color = fmix(color, vc.rgb, vc.a);",
                            "/* DRAWBUFFERS:045 */",
                    },
                    "gl_FragData[2].r = cloudDepth;",
                    "gl_FragData[2].r = cloudDepth; gl_FragData[2].g = clamp(max(vc.a, pc.a * pc.a), 0.0, 1.0); // Cosmic Render Compat: cloud mask"),
            // Solas V3.7b, lib/atmosphere/fog.glsl: the air fog. Water, blindness and darkness fog stay.
            new FilePatch("Solas", "air fog off where Cosmic draws terrain fog", "/lib/atmosphere/fog.glsl",
                    new String[]{
                            "void Fog(inout vec3 color, in vec3 viewPos, in vec3 atmosphereColor, in float z0) {",
                            "getNormalFog(color, atmosphereColor, viewPos, worldPos.xyz, lViewPos, lWorldPos, z0);",
                    },
                    "\tif (isEyeInWater < 1) {\n        getNormalFog(",
                    "\tif (isEyeInWater < 1 && cosmicTerrainFog < 0.5) { // Cosmic Render Compat\n        getNormalFog("),
            new FilePatch("Solas", "fog uniform", "/lib/atmosphere/fog.glsl",
                    new String[]{"void Fog(inout vec3 color, in vec3 viewPos, in vec3 atmosphereColor, in float z0) {"},
                    "void Fog(inout vec3 color, in vec3 viewPos, in vec3 atmosphereColor, in float z0) {",
                    "uniform float cosmicTerrainFog; // Cosmic Render Compat\n"
                            + "void Fog(inout vec3 color, in vec3 viewPos, in vec3 atmosphereColor, in float z0) {"),
            // Solas V3.7b, lib/color/lightColor.glsl: daytime sunlight colour.
            new FilePatch("Solas", "sunlight tinted by Cosmic's star", "/lib/color/lightColor.glsl",
                    new String[]{
                            "vec3 lightSun = fmix(fmix(fmix(lightSunrise, lightMorning, timeBrightnessSqrt), fmix(lightEvening, lightSunset, 1.0 - timeBrightnessSqrt), mefade), lightDay, dfade);",
                            "vec3 lightColRaw = fmix(lightNight, lightSun, sunVisibility);",
                    },
                    "vec3 lightColRaw = fmix(lightNight, lightSun, sunVisibility);",
                    // programs Oculus does not build (Voxy's far terrain copies) never get the value: unset reads as 0,
                    // which must mean "no tint", not "no sunlight"
                    "uniform vec3 cosmicSunTint; // Cosmic Render Compat\n"
                            + "vec3 lightColRaw = fmix(lightNight, lightSun * (dot(cosmicSunTint, cosmicSunTint) > 0.0 ? cosmicSunTint : vec3(1.0)), sunVisibility);"),
    };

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
        if (source == null) return null;
        String normalized = path.replace('\\', '/');
        String result = source;
        for (FilePatch patch : PATCHES) {
            if (!normalized.endsWith(patch.file)) continue;
            String patched = apply(patch, result);
            if (patched == result) continue;
            result = patched;
            if (patch.file.endsWith("/deferred1.glsl")) {
                cloudMaskBuffer = 5;
                cloudMaskChannel = 1;
            }
            CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] {}: {}", patch.pack, patch.what);
        }
        return result;
    }

    private static String apply(FilePatch patch, String source) {
        // packs are read with their own line endings; patch against \n and put \r\n back if the file uses it
        boolean crlf = source.contains("\r\n");
        String text = crlf ? source.replace("\r\n", "\n") : source;
        for (String line : patch.signature) {
            if (!text.contains(line)) return source;
        }
        int at = text.indexOf(patch.anchor);
        if (at < 0 || text.indexOf(patch.anchor, at + 1) >= 0) return source;
        String patched = text.substring(0, at) + patch.replacement + text.substring(at + patch.anchor.length());
        return crlf ? patched.replace("\n", "\r\n") : patched;
    }
}
