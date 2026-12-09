package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Runs once per frame after the shader pack's last pass. Copies Cosmic's captured sky onto every pixel
 * that still shows sky: near terrain (main depth) and Voxy far terrain (Voxy depth) both block it.
 * One full-screen triangle; all GL state it touches is put back.
 */
public final class SkyComposite {
    private static final int UNITS = 3;
    private static final int[] VIEWPORT = new int[4];
    private static final int[] TEXTURES = new int[UNITS];
    private static final int[] SAMPLERS = new int[UNITS];
    private static final float[] VOXY = new float[2];
    private static int program;
    private static int vao;
    private static int framebuffer;
    private static int framebufferColour;
    private static int framebufferWidth;
    private static int framebufferHeight;
    private static int hasFarDepthLocation;
    private static int farClearDepthLocation;
    private static boolean failed;
    private static boolean reported;

    private SkyComposite() {
    }

    public static void render() {
        int sky = SkyCapture.takeSkyTexture();
        if (sky == 0 || failed) return;

        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        if (ModList.get().isLoaded("voxy")) {
            VoxyDepth.read(VOXY);
        } else {
            VOXY[0] = 0f;
            VOXY[1] = 1f;
        }
        int farDepth = (int) VOXY[0];

        int oldProgram = GL32C.glGetInteger(GL32C.GL_CURRENT_PROGRAM);
        int oldVao = GL32C.glGetInteger(GL32C.GL_VERTEX_ARRAY_BINDING);
        int oldRead = GL32C.glGetInteger(GL32C.GL_READ_FRAMEBUFFER_BINDING);
        int oldDraw = GL32C.glGetInteger(GL32C.GL_DRAW_FRAMEBUFFER_BINDING);
        int oldActive = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
        GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, VIEWPORT);
        boolean blend = GL32C.glIsEnabled(GL32C.GL_BLEND);
        boolean depthTest = GL32C.glIsEnabled(GL32C.GL_DEPTH_TEST);
        boolean cull = GL32C.glIsEnabled(GL32C.GL_CULL_FACE);
        boolean scissor = GL32C.glIsEnabled(GL32C.GL_SCISSOR_TEST);
        boolean depthMask = GL32C.glGetBoolean(GL32C.GL_DEPTH_WRITEMASK);
        for (int i = 0; i < UNITS; i++) {
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + i);
            TEXTURES[i] = GL32C.glGetInteger(GL32C.GL_TEXTURE_BINDING_2D);
            SAMPLERS[i] = GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, i);
        }
        try {
            if (program == 0) initialize();
            GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, colourOnlyFramebuffer(target.getColorTextureId(), target.width, target.height));
            GL32C.glViewport(0, 0, target.viewWidth, target.viewHeight);
            GL32C.glDisable(GL32C.GL_BLEND);
            GL32C.glDisable(GL32C.GL_DEPTH_TEST);
            GL32C.glDisable(GL32C.GL_CULL_FACE);
            GL32C.glDisable(GL32C.GL_SCISSOR_TEST);
            GL32C.glDepthMask(false);
            GL32C.glUseProgram(program);
            bind(0, sky);
            bind(1, target.getDepthTextureId());
            bind(2, farDepth != 0 ? farDepth : target.getDepthTextureId());
            GL32C.glUniform1i(hasFarDepthLocation, farDepth != 0 ? 1 : 0);
            GL32C.glUniform1f(farClearDepthLocation, VOXY[1]);
            GL32C.glBindVertexArray(vao);
            GL32C.glDrawArrays(GL32C.GL_TRIANGLES, 0, 3);
            if (!reported) {
                reported = true;
                CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Cosmic sky composited over the shader pack (Voxy depth {})",
                        farDepth != 0 ? "used" : "not present");
            }
        } catch (RuntimeException error) {
            // Never take the frame down: log once and leave the pack's own sky.
            failed = true;
            CosmicRenderCompat.LOGGER.error("[Cosmic Render Compat] Sky composite disabled", error);
        } finally {
            for (int i = 0; i < UNITS; i++) {
                GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + i);
                GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, TEXTURES[i]);
                GL33C.glBindSampler(i, SAMPLERS[i]);
            }
            GL32C.glActiveTexture(oldActive);
            GL32C.glUseProgram(oldProgram);
            GL32C.glBindVertexArray(oldVao);
            GL32C.glDepthMask(depthMask);
            restore(GL32C.GL_BLEND, blend);
            restore(GL32C.GL_DEPTH_TEST, depthTest);
            restore(GL32C.GL_CULL_FACE, cull);
            restore(GL32C.GL_SCISSOR_TEST, scissor);
            GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, oldRead);
            GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, oldDraw);
            GL32C.glViewport(VIEWPORT[0], VIEWPORT[1], VIEWPORT[2], VIEWPORT[3]);
        }
    }

    /**
     * The main target's colour with no depth attached. The pass samples the main depth texture, and sampling a texture
     * that is attached to the bound draw framebuffer is a feedback loop: undefined in GL. On real drivers it reads
     * still-compressed depth tiles as "nothing here", so sky got painted over terrain in tiles and straight cuts.
     */
    private static int colourOnlyFramebuffer(int colourTexture, int width, int height) {
        if (framebuffer == 0) framebuffer = GL32C.glGenFramebuffers();
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, framebuffer);
        // a resize can hand the new texture the old id, so the size is checked too
        if (colourTexture != framebufferColour || width != framebufferWidth || height != framebufferHeight) {
            GL32C.glFramebufferTexture2D(GL32C.GL_DRAW_FRAMEBUFFER, GL32C.GL_COLOR_ATTACHMENT0, GL32C.GL_TEXTURE_2D, colourTexture, 0);
            framebufferColour = colourTexture;
            framebufferWidth = width;
            framebufferHeight = height;
        }
        return framebuffer;
    }

    private static void bind(int unit, int texture) {
        GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + unit);
        GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, texture);
        GL33C.glBindSampler(unit, 0);
    }

    private static void restore(int capability, boolean enabled) {
        if (enabled) GL32C.glEnable(capability);
        else GL32C.glDisable(capability);
    }

    private static void initialize() {
        int vertex = compile(GL32C.GL_VERTEX_SHADER, "sky_composite.vsh");
        int fragment = compile(GL32C.GL_FRAGMENT_SHADER, "sky_composite.fsh");
        int linked = GL32C.glCreateProgram();
        GL32C.glAttachShader(linked, vertex);
        GL32C.glAttachShader(linked, fragment);
        GL32C.glLinkProgram(linked);
        GL32C.glDeleteShader(vertex);
        GL32C.glDeleteShader(fragment);
        if (GL32C.glGetProgrami(linked, GL32C.GL_LINK_STATUS) == 0) {
            String log = GL32C.glGetProgramInfoLog(linked);
            GL32C.glDeleteProgram(linked);
            throw new IllegalStateException("sky_composite link failed: " + log);
        }
        GL32C.glUseProgram(linked);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "CosmicSky"), 0);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "NearDepth"), 1);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "FarDepth"), 2);
        hasFarDepthLocation = GL32C.glGetUniformLocation(linked, "HasFarDepth");
        farClearDepthLocation = GL32C.glGetUniformLocation(linked, "FarClearDepth");
        vao = GL32C.glGenVertexArrays();
        program = linked;
    }

    private static int compile(int type, String name) {
        String source;
        try (InputStream input = SkyComposite.class.getResourceAsStream("/assets/cosmic_render_compat/shaders/" + name)) {
            if (input == null) throw new IllegalStateException("Missing shader " + name);
            source = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read shader " + name, error);
        }
        int shader = GL32C.glCreateShader(type);
        GL32C.glShaderSource(shader, source);
        GL32C.glCompileShader(shader);
        if (GL32C.glGetShaderi(shader, GL32C.GL_COMPILE_STATUS) == 0) {
            String log = GL32C.glGetShaderInfoLog(shader);
            GL32C.glDeleteShader(shader);
            throw new IllegalStateException(name + " failed: " + log);
        }
        return shader;
    }
}
