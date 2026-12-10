package com.kravis.cosmiccompat;

import net.minecraft.client.Minecraft;
import net.soul.shade.api.registry.attachment.AttachmentRegistration;
import net.soul.shade.impl.client.extension.maintarget.MainTargetExtension;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL20C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;

/**
 * Shaders off: Voxy's final blit puts far terrain onto Minecraft's main target while Soul Shade's extra
 * outputs (bloom, ...) are still enabled on it. The blit shader writes one colour only, so:
 * 1. the extra outputs get undefined values (GL spec), and
 * 2. the sun/sky bloom already in the bloom layer stays under the far terrain, and Soul Shade's bloom pass
 *    then shines it through the hills (the yellow-white wash).
 * Fix: draw the blit to colour 0 only, then draw the same blit a second time into the bloom layer only with
 * blend (ZERO, ZERO). The second pass discards and depth-tests exactly like the first one, so bloom becomes 0
 * on every far-terrain pixel that is really visible, and nowhere else (near terrain in front keeps its bloom).
 * Only loaded from voxy.soulshade.VoxyBloomCoverMixin, which CompatMixinPlugin applies only with Voxy and Soul Shade.
 * No heap allocations: GL state is read into plain ints and the draw-buffer lists live on LWJGL's MemoryStack.
 */
public final class LodBloomCover {
    private static final int MAX_SAVED = 16;
    private static final int[] SAVED_DRAW_BUFFERS = new int[MAX_SAVED];
    private static int savedCount;
    private static int bloomLocation = -1;

    private LodBloomCover() {
    }

    /**
     * Before the blit. Limits the destination's draw buffers to colour 0 when Soul Shade's extra outputs are on.
     * @return true when state was changed and {@link #restore} must run after the blit
     */
    public static boolean limitToColour(int destination) {
        var main = Minecraft.getInstance().getMainRenderTarget();
        if (destination != main.frameBufferId || !(main instanceof MainTargetExtension extension)) return false;

        GL30C.glBindFramebuffer(GL30C.GL_FRAMEBUFFER, destination);
        int max = Math.min(MAX_SAVED, GL11C.glGetInteger(GL20C.GL_MAX_DRAW_BUFFERS));
        savedCount = 0;
        for (int i = 0; i < max; i++) {
            int buffer = GL11C.glGetInteger(GL20C.GL_DRAW_BUFFER0 + i);
            SAVED_DRAW_BUFFERS[i] = buffer;
            if (buffer != GL11C.GL_NONE) savedCount = i + 1;
        }
        if (savedCount <= 1) return false;

        AttachmentRegistration bloom = extension.getAttachmentRegistration("shade", "bloom");
        int location = bloom == null ? -1 : bloom.getLocation();
        bloomLocation = location > 0 && location < savedCount
                && SAVED_DRAW_BUFFERS[location] == GL30C.GL_COLOR_ATTACHMENT0 + location ? location : -1;

        GL20C.glDrawBuffers(GL30C.GL_COLOR_ATTACHMENT0);
        return true;
    }

    /** True when the bloom layer is live and the second (bloom-clearing) blit should run. */
    public static boolean bloomLive() {
        return bloomLocation > 0;
    }

    /**
     * Between the two blits: route output to the bloom layer only and make every passing fragment write 0.
     * {@link #restore} puts everything back.
     */
    public static void routeToBloomAsZero() {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer bloomOnly = stack.mallocInt(bloomLocation + 1);
            for (int i = 0; i < bloomLocation; i++) bloomOnly.put(i, GL11C.GL_NONE);
            bloomOnly.put(bloomLocation, GL30C.GL_COLOR_ATTACHMENT0 + bloomLocation);
            GL20C.glDrawBuffers(bloomOnly);
        }
        GL14C.glBlendFuncSeparate(GL11C.GL_ZERO, GL11C.GL_ZERO, GL11C.GL_ZERO, GL11C.GL_ZERO);
    }

    // values read before the bloom pass, put back after it
    private static int blendSrcRgb;
    private static int blendDstRgb;
    private static int blendSrcAlpha;
    private static int blendDstAlpha;
    private static int depthFunc;
    private static boolean depthMask;

    public static void saveBlendAndDepth() {
        blendSrcRgb = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB);
        blendDstRgb = GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB);
        blendSrcAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA);
        blendDstAlpha = GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA);
        depthFunc = GL11C.glGetInteger(GL11C.GL_DEPTH_FUNC);
        depthMask = GL11C.glGetBoolean(GL11C.GL_DEPTH_WRITEMASK);
        // the second blit writes the same depth as the first one: it must pass on equal, and needs no depth write
        GL11C.glDepthFunc(GL11C.GL_LEQUAL);
        GL11C.glDepthMask(false);
    }

    /** After the blit(s): the destination is still bound, put its draw buffers and the blend/depth state back. */
    public static void restore(boolean bloomPassRan) {
        if (bloomPassRan) {
            GL14C.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
            GL11C.glDepthFunc(depthFunc);
            GL11C.glDepthMask(depthMask);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer saved = stack.mallocInt(savedCount);
            for (int i = 0; i < savedCount; i++) saved.put(i, SAVED_DRAW_BUFFERS[i]);
            GL20C.glDrawBuffers(saved);
        }
    }
}
