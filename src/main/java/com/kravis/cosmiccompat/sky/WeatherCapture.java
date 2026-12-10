package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.mixin.MinecraftMainTargetAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

import java.nio.FloatBuffer;

/**
 * Draws Cosmic's weather step (meteors, tornado funnels) into a private canvas while a shader pack runs.
 * Drawn into the pack's buffers mid-frame, the pack's later passes treat those pixels as scene: its fog and
 * lighting repaint them, so funnels came out as flat grey shapes and meteors went see-through.
 * The canvas gets a copy of the scene depth first, so terrain in front still hides the weather.
 * Its colour is kept premultiplied (see {@link #alphaSrc}) and {@link SkyComposite#compositeFrame} lays it
 * over the finished frame. Use as arm() / draw / finish() in a try-finally: the capture itself only starts at the
 * first real draw ({@link #beforeDraw}), so frames without weather cost nothing. No per-frame allocation.
 */
public final class WeatherCapture {
    private static final int[] VIEWPORT = new int[4];
    private static final GlStateSnapshot DEPTH_COPY_STATE = new GlStateSnapshot(2);
    private static final VoxyDepth.Frame VOXY = new VoxyDepth.Frame();
    private static final boolean[] ZERO_TO_ONE = new boolean[1];
    private static final Matrix4f FAR_TO_SCENE = new Matrix4f();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static SkyCanvas canvas;
    private static RenderTarget main;
    private static int oldRead;
    private static int oldDraw;
    private static boolean armed;
    private static boolean active;
    private static boolean hasContent;
    private static int depthProgram;
    private static int depthVao;
    private static boolean failed;
    private static int hasFarDepthLocation;
    private static int farClearDepthLocation;
    private static int zeroToOneLocation;
    private static int farToSceneLocation;

    private WeatherCapture() {
    }

    /** True while weather draws go into the canvas. */
    public static boolean active() {
        return active;
    }

    /**
     * Alpha blend factors to use while capturing, for a draw that blends colour with dstRgb.
     * Additive draws (dst = ONE) must not change coverage; everything else keeps the standard "over" alpha,
     * which together with a canvas cleared to 0 leaves the colour premultiplied.
     */
    public static int alphaSrc(int dstRgb) {
        return dstRgb == GL32C.GL_ONE ? GL32C.GL_ZERO : GL32C.GL_ONE;
    }

    public static int alphaDst(int dstRgb) {
        return dstRgb == GL32C.GL_ONE ? GL32C.GL_ONE : GL32C.GL_ONE_MINUS_SRC_ALPHA;
    }

    /** Weather may draw from here on; nothing happens until it does. */
    public static void arm() {
        armed = true;
    }

    /** Called right before every Soul Shade draw: starts the capture on the first draw while armed. */
    public static void beforeDraw() {
        if (armed && !active) begin();
    }

    /** Ends the armed window, and the capture if one started. Always call after arm(). */
    public static void finish() {
        armed = false;
        if (active) end();
    }

    private static void begin() {
        Minecraft client = Minecraft.getInstance();
        main = client.getMainRenderTarget();
        oldRead = GL32C.glGetInteger(GL32C.GL_READ_FRAMEBUFFER_BINDING);
        oldDraw = GL32C.glGetInteger(GL32C.GL_DRAW_FRAMEBUFFER_BINDING);
        GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, VIEWPORT);
        if (canvas == null || canvas.width != main.width || canvas.height != main.height) {
            if (canvas != null) canvas.destroyBuffers();
            canvas = new SkyCanvas(main.width, main.height);
            hasContent = false;
        }
        if (!hasContent) {
            // first weather draw this frame: empty colour, scene depth
            canvas.setClearColor(0f, 0f, 0f, 0f);
            canvas.clear(Minecraft.ON_OSX);
            copyDepth(main.getDepthTextureId());
            hasContent = true;
        }
        ((MinecraftMainTargetAccessor) client).cosmicRenderCompat$setMainRenderTarget(canvas);
        canvas.bindWrite(true);
        active = true;
    }

    private static void end() {
        if (main == null) return;
        active = false;
        ((MinecraftMainTargetAccessor) Minecraft.getInstance()).cosmicRenderCompat$setMainRenderTarget(main);
        main = null;
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, oldRead);
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, oldDraw);
        RenderSystem.viewport(VIEWPORT[0], VIEWPORT[1], VIEWPORT[2], VIEWPORT[3]);
    }

    /** Depth of the weather canvas (scene depth plus the weather drawn into it). Read after takeTexture(). */
    static int depthTexture() {
        return canvas == null ? 0 : canvas.getDepthTextureId();
    }

    /** This frame's weather texture (premultiplied), once; 0 when nothing was drawn this frame. */
    static int takeTexture() {
        if (!hasContent || canvas == null) return 0;
        hasContent = false;
        return canvas.getColorTextureId();
    }

    // full-screen pass, not a blit: the pack may give the main target a different depth format than the canvas,
    // and a depth blit between formats is not allowed. Every GL state it touches is put back as it was.
    private static void copyDepth(int sceneDepth) {
        if (failed) return;
        // Voxy far terrain (shader packs keep it out of the main depth): its depth, turned into vanilla depth, also
        // hides the weather, so a far funnel stands behind a far hill
        int farDepth = 0;
        if (SkyComposite.VOXY_LOADED) {
            VoxyDepth.read(VOXY);
            if (VOXY.texture != 0 && VoxyDepth.farToScene(FAR_TO_SCENE, ZERO_TO_ONE)) farDepth = VOXY.texture;
        }
        DEPTH_COPY_STATE.save();
        try {
            if (depthProgram == 0) initialize();
            GL32C.glBindFramebuffer(GL32C.GL_FRAMEBUFFER, canvas.frameBufferId);
            GL32C.glViewport(0, 0, canvas.width, canvas.height);
            GL32C.glColorMask(false, false, false, false);
            GL32C.glEnable(GL32C.GL_DEPTH_TEST);
            GL32C.glDepthFunc(GL32C.GL_ALWAYS);
            GL32C.glDepthMask(true);
            GL32C.glDisable(GL32C.GL_BLEND);
            GL32C.glDisable(GL32C.GL_CULL_FACE);
            GL32C.glDisable(GL32C.GL_SCISSOR_TEST);
            GL32C.glUseProgram(depthProgram);
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, sceneDepth);
            GL33C.glBindSampler(0, 0);
            GL32C.glActiveTexture(GL32C.GL_TEXTURE1);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, farDepth != 0 ? farDepth : sceneDepth);
            GL33C.glBindSampler(1, 0);
            GL32C.glUniform1i(hasFarDepthLocation, farDepth != 0 ? 1 : 0);
            GL32C.glUniform1f(farClearDepthLocation, VOXY.clearDepth);
            GL32C.glUniform1i(zeroToOneLocation, ZERO_TO_ONE[0] ? 1 : 0);
            if (farDepth != 0) GL32C.glUniformMatrix4fv(farToSceneLocation, false, FAR_TO_SCENE.get(MATRIX));
            GL32C.glBindVertexArray(depthVao);
            GL32C.glDrawArrays(GL32C.GL_TRIANGLES, 0, 3);
        } catch (RuntimeException error) {
            // without the depth copy weather would show through terrain; leave the canvas depth cleared instead
            failed = true;
            CosmicRenderCompat.LOGGER.error("[Cosmic Render Compat] Weather depth copy disabled", error);
        } finally {
            DEPTH_COPY_STATE.restore();
        }
    }

    private static void initialize() {
        int linked = CompatShaders.link("sky_composite.vsh", "depth_copy.fsh");
        GL32C.glUseProgram(linked);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "SceneDepth"), 0);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "FarDepth"), 1);
        hasFarDepthLocation = GL32C.glGetUniformLocation(linked, "HasFarDepth");
        farClearDepthLocation = GL32C.glGetUniformLocation(linked, "FarClearDepth");
        zeroToOneLocation = GL32C.glGetUniformLocation(linked, "ZeroToOne");
        farToSceneLocation = GL32C.glGetUniformLocation(linked, "FarToScene");
        depthVao = GL32C.glGenVertexArrays();
        depthProgram = linked;
    }
}
