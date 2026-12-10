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
    /** True when that channel holds cloud transmittance (1 = clear) instead of coverage (1 = cloud). */
    private static volatile boolean cloudMaskInverted;

    /**
     * One exact-text edit. maskBuffer/maskChannel: where the pack's cloud mask ends up once this patch is applied
     * (-1 = this patch is not the cloud mask); maskInverted: the channel holds transmittance, not coverage.
     */
    private record FilePatch(String pack, String what, String file, String[] signature, String anchor, String replacement,
                             int maskBuffer, int maskChannel, boolean maskInverted) {
        FilePatch(String pack, String what, String file, String[] signature, String anchor, String replacement) {
            this(pack, what, file, signature, anchor, replacement, -1, 0, false);
        }

        FilePatch(String pack, String what, String file, String[] signature, String anchor, String replacement,
                  int maskBuffer, int maskChannel) {
            this(pack, what, file, signature, anchor, replacement, maskBuffer, maskChannel, false);
        }
    }

    /** Photon declares the fog uniform in several files; one program can include more than one of them. */
    private static final String PHOTON_FOG_UNIFORM = "#ifndef COSMIC_TERRAIN_FOG_UNIFORM\n#define COSMIC_TERRAIN_FOG_UNIFORM\n"
            + "uniform float cosmicTerrainFog; // Cosmic Render Compat\n#endif\n";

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
                    "gl_FragData[2].r = cloudDepth; gl_FragData[2].g = clamp(max(vc.a, pc.a * pc.a), 0.0, 1.0); // Cosmic Render Compat: cloud mask",
                    5, 1),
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
            // Complementary Unbound r5.9.3, program/deferred1.glsl: volumetric clouds are mixed into the colour here.
            // Append the unused colortex9 to each output list. Neo Voxy enables the VOXY branches under Oculus.
            // Oculus uses the last active directive, so each branch writes the mask to the matching slot.
            new FilePatch("Complementary", "cloud mask (colortex9.r)", "/program/deferred1.glsl",
                    new String[]{"color = mix(color, vec4(clouds.rgb, 0.0), clouds.a);"},
                    """
                        /*DRAWBUFFERS:05*/
                        gl_FragData[0] = vec4(color.rgb, 1.0);
                        gl_FragData[1] = vec4(waterRefColor, cloudLinearDepth);

                        // same check as #ifdef PBR_REFLECTIONS but for Optifine to understand:
                        #if BLOCK_REFLECT_QUALITY >= 2 && RP_MODE >= 1
                            /*DRAWBUFFERS:054*/
                            gl_FragData[2] = vec4(mat3(gbufferModelViewInverse) * normalM, sqrt(fresnelM * color.a));

                            #ifdef VOXY
                                /* RENDERTARGETS: 0,5,4,19 */
                                gl_FragData[3] = vec4(waterRefColor, cloudLinearDepth);

                                #if SHADOW_QUALITY > -1
                                    /* RENDERTARGETS: 0,5,4,19,18 */
                                    gl_FragData[4] = vec4(lodShadow, 1.0, 1.0, 1.0);
                                #endif
                            #endif
                        #elif defined VOXY
                            /* RENDERTARGETS: 0,5,19 */
                            gl_FragData[2] = vec4(waterRefColor, cloudLinearDepth);

                            #if SHADOW_QUALITY > -1
                                /* RENDERTARGETS: 0,5,19,18 */
                                gl_FragData[3] = vec4(lodShadow, 1.0, 1.0, 1.0);
                            #endif
                        #endif
                    }
                    """,
                    """
                        /* Cosmic Render Compat: the deferred pass writes every pixel. Disabling clears also tells
                           Oculus to copy the flipped mask into the main texture for the end-of-frame composite.
                        const int colortex9Format = R8;
                        const bool colortex9Clear = false;
                        */
                        vec4 cosmicCloudMask = vec4(clouds.a, 0.0, 0.0, 1.0);
                        /* RENDERTARGETS: 0,5,9 */
                        gl_FragData[0] = vec4(color.rgb, 1.0);
                        gl_FragData[1] = vec4(waterRefColor, cloudLinearDepth);
                        gl_FragData[2] = cosmicCloudMask;

                        #if BLOCK_REFLECT_QUALITY >= 2 && RP_MODE >= 1
                            /* RENDERTARGETS: 0,5,4,9 */
                            gl_FragData[2] = vec4(mat3(gbufferModelViewInverse) * normalM, sqrt(fresnelM * color.a));
                            gl_FragData[3] = cosmicCloudMask;

                            #ifdef VOXY
                                /* RENDERTARGETS: 0,5,4,19,9 */
                                gl_FragData[3] = vec4(waterRefColor, cloudLinearDepth);
                                gl_FragData[4] = cosmicCloudMask;

                                #if SHADOW_QUALITY > -1
                                    /* RENDERTARGETS: 0,5,4,19,18,9 */
                                    gl_FragData[4] = vec4(lodShadow, 1.0, 1.0, 1.0);
                                    gl_FragData[5] = cosmicCloudMask;
                                #endif
                            #endif
                        #elif defined VOXY
                            /* RENDERTARGETS: 0,5,19,9 */
                            gl_FragData[2] = vec4(waterRefColor, cloudLinearDepth);
                            gl_FragData[3] = cosmicCloudMask;

                            #if SHADOW_QUALITY > -1
                                /* RENDERTARGETS: 0,5,19,18,9 */
                                gl_FragData[3] = vec4(lodShadow, 1.0, 1.0, 1.0);
                                gl_FragData[4] = cosmicCloudMask;
                            #endif
                        #endif
                    }
                    """,
                    9, 0),
            // Complementary, lib/atmospherics/fog/mainFog.glsl: the air fog is atmospheric fog + border fog.
            // Cave, water, lava, powder snow, blindness and darkness fog stay.
            new FilePatch("Complementary", "atmospheric fog off where Cosmic draws terrain fog", "/lib/atmospherics/fog/mainFog.glsl",
                    new String[]{"void DoFog(inout vec4 color, inout float skyFade, float lViewPos, vec3 playerPos, float VdotU, float VdotS, float dither, bool isReflection, float lBlockPos) {"},
                    "        DoAtmosphericFog(color, playerPos, lViewPosAtm, VdotS, dither);",
                    "        if (cosmicTerrainFog < 0.5) DoAtmosphericFog(color, playerPos, lViewPosAtm, VdotS, dither); // Cosmic Render Compat"),
            new FilePatch("Complementary", "border fog off where Cosmic draws terrain fog", "/lib/atmospherics/fog/mainFog.glsl",
                    new String[]{"void DoFog(inout vec4 color, inout float skyFade, float lViewPos, vec3 playerPos, float VdotU, float VdotS, float dither, bool isReflection, float lBlockPos) {"},
                    "        DoBorderFog(color, skyFade, max(length(playerPos.xz), abs(playerPos.y)), VdotU, VdotS, dither);",
                    "        if (cosmicTerrainFog < 0.5) DoBorderFog(color, skyFade, max(length(playerPos.xz), abs(playerPos.y)), VdotU, VdotS, dither); // Cosmic Render Compat"),
            new FilePatch("Complementary", "fog uniform", "/lib/atmospherics/fog/mainFog.glsl",
                    new String[]{"void DoFog(inout vec4 color, inout float skyFade, float lViewPos, vec3 playerPos, float VdotU, float VdotS, float dither, bool isReflection, float lBlockPos) {"},
                    "void DoFog(inout vec4 color, inout float skyFade, float lViewPos, vec3 playerPos, float VdotU, float VdotS, float dither, bool isReflection, float lBlockPos) {",
                    "uniform float cosmicTerrainFog; // Cosmic Render Compat\n"
                            + "void DoFog(inout vec4 color, inout float skyFade, float lViewPos, vec3 playerPos, float VdotU, float VdotS, float dither, bool isReflection, float lBlockPos) {"),
            // Complementary, lib/colors/lightAndAmbientColors.glsl: daytime light colour (ground, clouds, light shafts).
            new FilePatch("Complementary", "sunlight tinted by Cosmic's star", "/lib/colors/lightAndAmbientColors.glsl",
                    new String[]{
                            "vec3 clearLightColor   = mix(nightClearLightColor, dayLightColor, sunVisibility2);",
                    },
                    "        vec3 dayLightColor   = mix(sunsetClearLightColor, noonClearLightColor, noonFactorDM);",
                    "        uniform vec3 cosmicSunTint; // Cosmic Render Compat (unset reads as 0 = no tint)\n"
                            + "        vec3 dayLightColor   = mix(sunsetClearLightColor, noonClearLightColor, noonFactorDM)"
                            + " * (dot(cosmicSunTint, cosmicSunTint) > 0.0 ? cosmicSunTint : vec3(1.0));"),
            // Complementary computes its own sun position from time of day. Use Cosmic's direction for cloud
            // scattering so the highlight lines up with its visible sun, including in cloud reflections.
            new FilePatch("Complementary", "cloud scattering follows Cosmic's sun", "/lib/atmospherics/clouds/mainClouds.glsl",
                    new String[]{"cameraPos, nPlayerPos, lViewPosM, VdotS, VdotU, dither);"},
                    """
                    vec4 GetClouds(inout float cloudLinearDepth, float skyFade, vec3 cameraPosOffset, vec3 playerPos,
                                   float lViewPos, float VdotS, float VdotU, float dither, vec3 auroraBorealis, vec3 nightNebula) {
                        vec4 clouds = vec4(0.0);

                        vec3 nPlayerPos = normalize(playerPos);
                    """,
                    """
                    uniform vec3 cosmicSunDirection; // Zero when Cosmic's direction is unavailable.

                    vec4 GetClouds(inout float cloudLinearDepth, float skyFade, vec3 cameraPosOffset, vec3 playerPos,
                                   float lViewPos, float VdotS, float VdotU, float dither, vec3 auroraBorealis, vec3 nightNebula) {
                        vec4 clouds = vec4(0.0);

                        vec3 nPlayerPos = normalize(playerPos);
                        if (dot(cosmicSunDirection, cosmicSunDirection) > 0.0) {
                            VdotS = dot(nPlayerPos, cosmicSunDirection);
                        }
                    """),
            // The pack's discs can leak through translucent clouds before the final Cosmic sky composite.
            // Unbound defaults to procedural discs. The classic style uses the textured sky program.
            new FilePatch("Complementary", "procedural sky ownership uniform", "/program/gbuffers_skybasic.glsl",
                    new String[]{"if (absVdotS > sunSizeFactor1) {", "vec4 color = vec4(glColor.rgb, 1.0);"},
                    "//Program//\nvoid main() {\n    vec4 color = vec4(glColor.rgb, 1.0);",
                    "uniform float cosmicSkyActive; // Cosmic Render Compat\n\n"
                            + "//Program//\nvoid main() {\n    vec4 color = vec4(glColor.rgb, 1.0);"),
            new FilePatch("Complementary", "procedural sun and moon hidden under Cosmic sky", "/program/gbuffers_skybasic.glsl",
                    new String[]{"uniform float cosmicSkyActive;"},
                    "if (absVdotS > sunSizeFactor1) {",
                    "if (cosmicSkyActive < 0.5 && absVdotS > sunSizeFactor1) {"),
            new FilePatch("Complementary", "textured sky ownership uniform", "/program/gbuffers_skytextured.glsl",
                    new String[]{"if (isSun || isMoon) {", "vec2 tSize = textureSize(tex, 0);"},
                    "//Program//\nvoid main() {\n    #ifdef OVERWORLD\n        vec2 tSize = textureSize(tex, 0);",
                    "uniform float cosmicSkyActive; // Cosmic Render Compat\n\n"
                            + "//Program//\nvoid main() {\n    #ifdef OVERWORLD\n        vec2 tSize = textureSize(tex, 0);"),
            new FilePatch("Complementary", "textured sun and moon hidden under Cosmic sky", "/program/gbuffers_skytextured.glsl",
                    new String[]{"uniform float cosmicSkyActive;"},
                    "if (isSun || isMoon) {\n            #if SUN_MOON_STYLE >= 2",
                    "if (isSun || isMoon) {\n            if (cosmicSkyActive > 0.5) discard;\n            #if SUN_MOON_STYLE >= 2"),
            // Photon v1.3b, program/d2_clouds_upscaling.fsh: the full-size cloud result goes to colortex11 every
            // frame, alpha = transmittance (1 = clear sky). Read it as the mask directly: no new output needed,
            // and Photon uses every colortex 0-15. Not cleared, so Oculus copies the newest frame to the main texture.
            // This patch only adds a comment: it marks the pack version the mask layout was checked against.
            new FilePatch("Photon", "cloud mask (colortex11.a, transmittance)", "/program/d2_clouds_upscaling.fsh",
                    new String[]{
                            "layout(location = 0) out vec4 clouds_history;",
                            "clouds_history = max0(mix(current, history, history_weight));",
                    },
                    "/* RENDERTARGETS: 11,12 */",
                    "/* RENDERTARGETS: 11,12 */ // Cosmic Render Compat: colortex11.a is read as the cloud mask",
                    11, 3, true),
            // Photon, program/c0_vl.fsh: volumetric air fog (Earth haze + light shafts). Skipped where Cosmic draws
            // its terrain fog, which also saves the raymarch there. Water fog stays.
            new FilePatch("Photon", "fog uniform (volumetric pass)", "/program/c0_vl.fsh",
                    new String[]{"mat2x3 fog = raymarch_air_fog("},
                    "void main() {\n    ivec2 fog_texel = ivec2(gl_FragCoord.xy);",
                    PHOTON_FOG_UNIFORM + "void main() {\n    ivec2 fog_texel = ivec2(gl_FragCoord.xy);"),
            new FilePatch("Photon", "volumetric air fog off where Cosmic draws terrain fog", "/program/c0_vl.fsh",
                    new String[]{"fog_scattering = fog[0];", "fog_transmittance = fog[1];"},
                    "#if defined WORLD_OVERWORLD\n            mat2x3 fog = raymarch_air_fog(",
                    "#if defined WORLD_OVERWORLD\n            mat2x3 fog = cosmicTerrainFog > 0.5 ? mat2x3(vec3(0.0), vec3(1.0)) : raymarch_air_fog( // Cosmic Render Compat"),
            // Photon, include/fog/simple_fog.glsl: border fog (used by deferred shading and the layer blend).
            new FilePatch("Photon", "fog uniform (border fog)", "/include/fog/simple_fog.glsl",
                    new String[]{"vec4 common_fog(float view_dist, const bool sky) {"},
                    "float border_fog(vec3 scene_pos, vec3 world_dir) {",
                    PHOTON_FOG_UNIFORM + "float border_fog(vec3 scene_pos, vec3 world_dir) {"),
            new FilePatch("Photon", "border fog off where Cosmic draws terrain fog", "/include/fog/simple_fog.glsl",
                    new String[]{"float border_fog(vec3 scene_pos, vec3 world_dir) {"},
                    "    return fog;\n}\n\nvec4 common_fog(float view_dist, const bool sky) {",
                    "    return cosmicTerrainFog > 0.5 ? 1.0 : fog; // Cosmic Render Compat\n}\n\nvec4 common_fog(float view_dist, const bool sky) {"),
            // Photon, include/fog/overworld/analytic.glsl: the cheap air fog used when volumetric fog is off.
            new FilePatch("Photon", "analytic air fog off where Cosmic draws terrain fog", "/include/fog/overworld/analytic.glsl",
                    new String[]{"vec3 transmittance = exp(-optical_depth);"},
                    "mat2x3 air_fog_analytic(\n    vec3 ray_origin_world,\n    vec3 ray_end_world,\n    bool sky,\n    float skylight,\n    float shadow\n) {\n",
                    PHOTON_FOG_UNIFORM
                            + "mat2x3 air_fog_analytic(\n    vec3 ray_origin_world,\n    vec3 ray_end_world,\n    bool sky,\n    float skylight,\n    float shadow\n) {\n"
                            + "    if (cosmicTerrainFog > 0.5) return mat2x3(vec3(0.0), vec3(1.0)); // Cosmic Render Compat\n"),
            // Photon, include/lighting/colors/light_color.glsl: daytime sun tint (moonlight untouched). The file has
            // an include guard, so the uniform is declared once per program.
            new FilePatch("Photon", "sunlight tinted by Cosmic's star", "/include/lighting/colors/light_color.glsl",
                    new String[]{"vec3 get_sun_tint() {", "#define INCLUDE_LIGHTING_COLORS_LIGHT_COLOR"},
                    "    return morning_evening_tint * blue_hour_tint * user_tint;\n}",
                    "    return morning_evening_tint * blue_hour_tint * user_tint\n"
                            + "        * (dot(cosmicSunTint, cosmicSunTint) > 0.0 ? cosmicSunTint : vec3(1.0)); // Cosmic Render Compat\n}"),
            new FilePatch("Photon", "sun tint uniform", "/include/lighting/colors/light_color.glsl",
                    new String[]{"#define INCLUDE_LIGHTING_COLORS_LIGHT_COLOR"},
                    "vec3 get_sun_tint() {",
                    "uniform vec3 cosmicSunTint; // Cosmic Render Compat (unset reads as 0 = no tint)\nvec3 get_sun_tint() {"),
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

    public static boolean cloudMaskInverted() {
        return cloudMaskInverted;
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
            if (patch.maskBuffer >= 0) {
                cloudMaskBuffer = patch.maskBuffer;
                cloudMaskChannel = patch.maskChannel;
                cloudMaskInverted = patch.maskInverted;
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
