package com.kravis.cosmiccompat;

import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL13C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.opengl.GL33C;
import org.lwjgl.opengl.GL45C;

/**
 * Voxy: close the 1-pixel seam between vanilla terrain and LOD terrain (the white chunk-edge dashes).
 * <p>
 * Seen 2026-12-10 (Mars, RD 8, ~80 blocks out, inside render distance): sky-coloured dots along chunk-border lines,
 * vanilla terrain on one side and LOD terrain on the other. Voxy may only draw where vanilla shows sky, and its
 * chunk-bound test (quads.frag) also throws away every LOD fragment that lies inside a vanilla section box. Right at
 * the edge where vanilla stops, a pixel can miss the vanilla triangles yet still fall inside the box, so neither side
 * draws it and the sky shows (flickers under a pack's TAA jitter).
 * <p>
 * Debug runs showed the hole touches vanilla terrain on one side only (a two-sided "crack" test fixed nothing), so
 * the box test is skipped only for a vanilla-sky pixel next to vanilla terrain. The rest of the test stays (stale LOD
 * blocks or coarser LOD hills must not show in the vanilla area); worst case is a 1-pixel LOD rim. Opaque terrain only:
 * translucent LOD keeps Voxy's own rule (its shoreline handling).
 * <p>
 * The patch is exact-text: if Voxy's shader changes, it is skipped and Voxy runs unchanged (dashes come back).
 */
public final class LodCrackFill {
    /** Texture unit for the vanilla depth copy. Voxy uses 0-2, Iris pack samplers start at 6. */
    public static final int UNIT = 5;

    private static final String MAIN_ANCHOR = "void main() {\n    if (hasDedicatedTrack()) discard;";
    private static final String TEST_ANCHOR = "    if (useChunkBounds && DEPTH_SCALAR_COMPARE(gl_FragCoord.z,\n"
            + "            texelFetch(depthTex, ivec2(gl_FragCoord.xy), 0).r)) {";

    private static final String HELPER = """
            layout(binding = 5) uniform sampler2D cosmicCompatVanillaDepth;

            bool cosmicCompatVanillaHit(ivec2 p, ivec2 size) {
                float d = texelFetch(cosmicCompatVanillaDepth, clamp(p, ivec2(0), size - 1), 0).r;
                return abs(d - FAR) >= 1e-5;
            }

            // True when this pixel is vanilla sky that touches vanilla terrain (one of its 8 neighbours).
            bool cosmicCompatVanillaSeam() {
            #ifdef TRANSLUCENT
                return false;
            #else
                ivec2 size = textureSize(cosmicCompatVanillaDepth, 0);
                ivec2 own = textureSize(depthTex, 0);
                if (size.x < 2 || size.y < 2 || own.x < 1 || own.y < 1) return false;
                ivec2 p = ivec2(gl_FragCoord.xy * vec2(size) / vec2(own));
                if (cosmicCompatVanillaHit(p, size)) return false;
                for (int y = -1; y <= 1; y++) {
                    for (int x = -1; x <= 1; x++) {
                        if ((x != 0 || y != 0) && cosmicCompatVanillaHit(p + ivec2(x, y), size)) return true;
                    }
                }
                return false;
            #endif
            }

            """;

    private static final String TEST_REPLACEMENT = "    if (useChunkBounds && DEPTH_SCALAR_COMPARE(gl_FragCoord.z,\n"
            + "            texelFetch(depthTex, ivec2(gl_FragCoord.xy), 0).r) && !cosmicCompatVanillaSeam()) {";

    // vanilla (or pack) depth texture of the frame Voxy is drawing into; 0 = unknown
    private static int vanillaDepth;
    private static boolean warned;

    // unit-5 state saved while Voxy draws, so GlStateManager's cache stays true
    private static boolean bound;
    private static int savedTexture;
    private static int savedSampler;

    private LodCrackFill() {
    }

    /** Patches Voxy's quads.frag. Both anchors must be found exactly once, or the source is returned unchanged. */
    public static String patchShader(String source) {
        boolean crlf = source.contains("\r\n");
        String text = crlf ? source.replace("\r\n", "\n") : source;
        int main = uniqueIndex(text, MAIN_ANCHOR);
        int test = uniqueIndex(text, TEST_ANCHOR);
        if (main < 0 || test < 0 || test < main) {
            if (!warned) {
                warned = true;
                CosmicRenderCompat.LOGGER.warn("[Cosmic Render Compat] Voxy quads.frag changed: crack fill not applied");
            }
            return source;
        }
        String patched = text.substring(0, test) + TEST_REPLACEMENT + text.substring(test + TEST_ANCHOR.length());
        patched = patched.substring(0, main) + HELPER + patched.substring(main);
        CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Voxy seam fill patched into quads.frag");
        return crlf ? patched.replace("\n", "\r\n") : patched;
    }

    private static int uniqueIndex(String text, String anchor) {
        int at = text.indexOf(anchor);
        if (at < 0 || text.indexOf(anchor, at + 1) >= 0) return -1;
        return at;
    }

    /** Called where Voxy copies the vanilla depth into its own stencil, once per frame. */
    public static void captureVanillaDepth(int sourceFrameBuffer) {
        // only a depth texture can be sampled. A pack may attach a renderbuffer instead: then the name is not a texture,
        // so bind nothing (texture 0) and the seam test finds no vanilla terrain, which leaves Voxy's rule unchanged
        int type = GL45C.glGetNamedFramebufferAttachmentParameteri(sourceFrameBuffer, GL30C.GL_DEPTH_ATTACHMENT,
                GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);
        vanillaDepth = type == GL11C.GL_TEXTURE
                ? GL45C.glGetNamedFramebufferAttachmentParameteri(sourceFrameBuffer, GL30C.GL_DEPTH_ATTACHMENT,
                        GL30C.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_NAME)
                : 0;
    }

    /** Binds the vanilla depth to {@link #UNIT} for Voxy's terrain draw, saving what was there. */
    public static void bind() {
        if (!bound) {
            int active = GL11C.glGetInteger(GL13C.GL_ACTIVE_TEXTURE);
            GL13C.glActiveTexture(GL13C.GL_TEXTURE0 + UNIT);
            savedTexture = GL11C.glGetInteger(GL11C.GL_TEXTURE_BINDING_2D);
            savedSampler = GL11C.glGetInteger(GL33C.GL_SAMPLER_BINDING);
            GL13C.glActiveTexture(active);
            bound = true;
        }
        GL45C.glBindTextureUnit(UNIT, vanillaDepth);
        // the depth texture's own filter may expect mipmaps it does not have (incomplete -> every read is 0),
        // so read it through a plain nearest sampler, as Voxy's own depth copy does
        GL33C.glBindSampler(UNIT, sampler());
    }

    private static int sampler;

    private static int sampler() {
        if (sampler == 0) {
            sampler = GL33C.glGenSamplers();
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MIN_FILTER, GL11C.GL_NEAREST);
            GL33C.glSamplerParameteri(sampler, GL11C.GL_TEXTURE_MAG_FILTER, GL11C.GL_NEAREST);
            GL33C.glSamplerParameteri(sampler, GL30C.GL_TEXTURE_COMPARE_MODE, GL11C.GL_NONE);
        }
        return sampler;
    }

    /** Puts {@link #UNIT} back the way it was before {@link #bind()}. */
    public static void restore() {
        if (!bound) return;
        bound = false;
        GL45C.glBindTextureUnit(UNIT, savedTexture);
        GL33C.glBindSampler(UNIT, savedSampler);
    }
}
