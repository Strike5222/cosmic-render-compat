package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.mixin.MinecraftMainTargetAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.GL32C;

/**
 * Draws Cosmic's sky step (AFTER_SKY) into a private canvas instead of the pack's buffers.
 * A pack's deferred/composite passes repaint every sky pixel with the pack's own sky; drawing into the
 * canvas keeps Cosmic's sky safe until {@link SkyComposite} lays it back over the sky pixels at frame end.
 * Use as begin() / draw / end() in a try-finally. No per-frame allocation.
 */
public final class SkyCapture {
    private static final int[] VIEWPORT = new int[4];
    private static SkyCanvas canvas;
    private static RenderTarget main;
    private static int oldRead;
    private static int oldDraw;
    private static boolean captured;

    private SkyCapture() {
    }

    public static void begin() {
        Minecraft client = Minecraft.getInstance();
        main = client.getMainRenderTarget();
        oldRead = GL32C.glGetInteger(GL32C.GL_READ_FRAMEBUFFER_BINDING);
        oldDraw = GL32C.glGetInteger(GL32C.GL_DRAW_FRAMEBUFFER_BINDING);
        GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, VIEWPORT);
        captured = false;
        if (canvas == null || canvas.width != main.width || canvas.height != main.height) {
            if (canvas != null) canvas.destroyBuffers();
            canvas = new SkyCanvas(main.width, main.height);
        }
        ((MinecraftMainTargetAccessor) client).cosmicRenderCompat$setMainRenderTarget(canvas);
        canvas.setClearColor(0f, 0f, 0f, 1f);
        canvas.clear(Minecraft.ON_OSX);
        canvas.bindWrite(true);
    }

    /** Always call after begin(), even if the draw threw. {@code drew} = the sky draw finished. */
    public static void end(boolean drew) {
        if (main == null) return;
        ((MinecraftMainTargetAccessor) Minecraft.getInstance()).cosmicRenderCompat$setMainRenderTarget(main);
        main = null;
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, oldRead);
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, oldDraw);
        RenderSystem.viewport(VIEWPORT[0], VIEWPORT[1], VIEWPORT[2], VIEWPORT[3]);
        captured = drew;
    }

    /** This frame's sky texture, once; 0 when nothing was captured this frame. */
    static int takeSkyTexture() {
        if (!captured || canvas == null) return 0;
        captured = false;
        return canvas.getColorTextureId();
    }
}
