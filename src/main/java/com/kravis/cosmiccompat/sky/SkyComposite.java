package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.pack.PackCloudMask;
import com.kravis.cosmiccompat.pack.CosmicPackUniforms;
import com.kravis.cosmiccompat.pack.PackPatches;
import net.distant.cosmos.api.universe.render.TerrainFog;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import java.nio.FloatBuffer;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraftforge.fml.ModList;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Runs once per frame after the shader pack's last pass ({@link #compositeFrame}), in three full-screen passes:
 * <ol>
 * <li>fog: on Cosmic planets, Cosmic's terrain fog over land and Voxy far land (the pack's own air fog is patched out);</li>
 * <li>sky: Cosmic's captured sky onto every pixel that still shows sky (near and Voxy far terrain both block it);</li>
 * <li>weather: Cosmic's captured weather (already depth-tested against the scene) over the result.</li>
 * </ol>
 * One full-screen triangle per pass. GL state is saved once before the passes and put back once after them, and
 * Voxy's depth is read once: every GL query makes the CPU wait for the driver.
 */
public final class SkyComposite {
    /** Read once: ModList is a lookup, and this runs every frame. */
    static final boolean VOXY_LOADED = ModList.get().isLoaded("voxy");

    private static final int UNITS = 4;
    private static final int[] VIEWPORT = new int[4];
    private static final int[] TEXTURES = new int[UNITS];
    private static final int[] SAMPLERS = new int[UNITS];
    private static final float[] VOXY = new float[2];
    private static final boolean[] ZERO_TO_ONE = new boolean[1];
    private static final Matrix4f FAR_TO_SCENE = new Matrix4f();
    private static final Matrix4f INVERSE_PROJECTION_VIEW = new Matrix4f();
    private static final Vector3f FOG_PARAMS = new Vector3f();
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static int vao;
    private static int framebuffer;
    private static int framebufferColour;
    private static int framebufferWidth;
    private static int framebufferHeight;
    private static boolean reported;

    // sky pass
    private static int skyProgram;
    private static int skyHasFarDepth;
    private static int skyFarClearDepth;
    private static int skyHasCloudMask;
    private static int skyCloudChannel;
    private static boolean skyFailed;

    // fog pass
    private static int fogProgram;
    private static int fogHasFarDepth;
    private static int fogFarClearDepth;
    private static int fogZeroToOne;
    private static int fogFarToScene;
    private static int fogInverseProjectionView;
    private static int fogParams;
    private static boolean fogFailed;

    // weather pass
    private static int weatherProgram;
    private static int weatherHasFog;
    private static int weatherInverseProjectionView;
    private static int weatherFogParams;
    private static boolean weatherFailed;

    // saved GL state, see save() / restore()
    private static int oldProgram;
    private static int oldVao;
    private static int oldRead;
    private static int oldDraw;
    private static int oldActive;
    private static int oldBlendSrcRgb;
    private static int oldBlendDstRgb;
    private static int oldBlendSrcAlpha;
    private static int oldBlendDstAlpha;
    private static boolean oldBlend;
    private static boolean oldDepthTest;
    private static boolean oldCull;
    private static boolean oldScissor;
    private static boolean oldDepthMask;

    private SkyComposite() {
    }

    /** All passes of this frame. Does nothing (and touches no GL state) on frames where no pass has work. */
    public static void compositeFrame() {
        // both captures are handed out once per frame: always take them, so a skipped frame never shows stale content
        int sky = SkyCapture.takeSkyTexture();
        int weather = WeatherCapture.takeTexture();
        boolean drawSky = sky != 0 && !skyFailed;
        boolean drawWeather = weather != 0 && !weatherFailed;
        boolean drawFog = !fogFailed && CosmicPackUniforms.terrainFogActive() && TerrainFog.drawn();
        if (!drawSky && !drawWeather && !drawFog) return;

        int farDepth = 0;
        boolean farToScene = false;
        VOXY[0] = 0f;
        VOXY[1] = 1f;
        ZERO_TO_ONE[0] = false;
        if (VOXY_LOADED && (drawSky || drawFog)) {
            VoxyDepth.read(VOXY);
            farDepth = (int) VOXY[0];
            farToScene = drawFog && farDepth != 0 && VoxyDepth.farToScene(FAR_TO_SCENE, ZERO_TO_ONE);
        }

        RenderTarget target = Minecraft.getInstance().getMainRenderTarget();
        save();
        try {
            if (vao == 0) vao = GL32C.glGenVertexArrays();
            setUp(target);
            GL32C.glBindVertexArray(vao);
            GL32C.glEnable(GL32C.GL_BLEND);
            if (drawFog) renderFog(target, farToScene ? farDepth : 0);
            if (drawSky) renderSky(target, sky, farDepth);
            if (drawWeather) renderWeather(weather);
        } finally {
            restore();
        }
    }

    /**
     * On Cosmic planets (not the overworld) the pack's own air fog is patched out (PackPatches) and Cosmic's terrain
     * fog is laid over the finished frame instead: land and Voxy far land fade into Cosmic's atmosphere colour, as
     * with shaders off. Airless planets draw no terrain fog, so nothing is added there either.
     */
    private static void renderFog(RenderTarget target, int farDepth) {
        try {
            if (fogProgram == 0) initializeFog();
            GL32C.glBlendFuncSeparate(GL32C.GL_SRC_ALPHA, GL32C.GL_ONE_MINUS_SRC_ALPHA, GL32C.GL_ZERO, GL32C.GL_ONE);
            GL32C.glUseProgram(fogProgram);
            bind(0, TerrainFog.atmosphereTexture());
            bind(1, target.getDepthTextureId());
            bind(2, farDepth != 0 ? farDepth : target.getDepthTextureId());
            GL32C.glUniform1i(fogHasFarDepth, farDepth != 0 ? 1 : 0);
            GL32C.glUniform1f(fogFarClearDepth, VOXY[1]);
            GL32C.glUniform1i(fogZeroToOne, ZERO_TO_ONE[0] ? 1 : 0);
            GL32C.glUniformMatrix4fv(fogFarToScene, false, FAR_TO_SCENE.get(MATRIX));
            setFogUniforms(fogInverseProjectionView, fogParams);
            GL32C.glDrawArrays(GL32C.GL_TRIANGLES, 0, 3);
        } catch (RuntimeException error) {
            fogFailed = true;
            CosmicRenderCompat.LOGGER.error("[Cosmic Render Compat] Terrain fog composite disabled", error);
        }
    }

    private static void renderSky(RenderTarget target, int sky, int farDepth) {
        // the pack draws its clouds in every dimension it treats as overworld. Keep them only where the dimension
        // itself has clouds (Cosmic sets none on Mars, the Moon, ...), so shaders on matches shaders off
        ClientLevel level = Minecraft.getInstance().level;
        boolean dimensionHasClouds = level != null && !Float.isNaN(level.effects().getCloudHeight());
        int cloudMask = dimensionHasClouds && PackPatches.cloudMaskBuffer() >= 0 ? PackCloudMask.texture() : 0;
        try {
            if (skyProgram == 0) initializeSky();
            // alpha = 1 - pack cloud coverage, so the pack's clouds stay in front of Cosmic's sky
            GL32C.glBlendFuncSeparate(GL32C.GL_SRC_ALPHA, GL32C.GL_ONE_MINUS_SRC_ALPHA, GL32C.GL_ZERO, GL32C.GL_ONE);
            GL32C.glUseProgram(skyProgram);
            bind(0, sky);
            bind(1, target.getDepthTextureId());
            bind(2, farDepth != 0 ? farDepth : target.getDepthTextureId());
            GL32C.glUniform1i(skyHasFarDepth, farDepth != 0 ? 1 : 0);
            GL32C.glUniform1f(skyFarClearDepth, VOXY[1]);
            bind(3, cloudMask != 0 ? cloudMask : sky);
            GL32C.glUniform1i(skyHasCloudMask, cloudMask != 0 ? 1 : 0);
            GL32C.glUniform1i(skyCloudChannel, PackPatches.cloudMaskChannel());
            GL32C.glDrawArrays(GL32C.GL_TRIANGLES, 0, 3);
            if (!reported) {
                reported = true;
                CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Cosmic sky composited over the shader pack (Voxy depth {})",
                        farDepth != 0 ? "used" : "not present");
            }
        } catch (RuntimeException error) {
            // Never take the frame down: log once and leave the pack's own sky.
            skyFailed = true;
            CosmicRenderCompat.LOGGER.error("[Cosmic Render Compat] Sky composite disabled", error);
        }
    }

    /** Lays the captured weather (premultiplied colour) over the finished frame, faded by Cosmic's terrain fog. */
    private static void renderWeather(int weather) {
        try {
            if (weatherProgram == 0) initializeWeather();
            GL32C.glBlendFuncSeparate(GL32C.GL_ONE, GL32C.GL_ONE_MINUS_SRC_ALPHA, GL32C.GL_ZERO, GL32C.GL_ONE);
            GL32C.glUseProgram(weatherProgram);
            bind(0, weather);
            boolean fog = TerrainFog.drawn();
            bind(1, WeatherCapture.depthTexture());
            bind(2, fog ? TerrainFog.atmosphereTexture() : weather);
            GL32C.glUniform1i(weatherHasFog, fog ? 1 : 0);
            if (fog) setFogUniforms(weatherInverseProjectionView, weatherFogParams);
            GL32C.glDrawArrays(GL32C.GL_TRIANGLES, 0, 3);
        } catch (RuntimeException error) {
            weatherFailed = true;
            CosmicRenderCompat.LOGGER.error("[Cosmic Render Compat] Weather composite disabled", error);
        }
    }

    private static void setFogUniforms(int inverseProjectionViewLocation, int fogParamsLocation) {
        GL32C.glUniformMatrix4fv(inverseProjectionViewLocation, false,
                TerrainFog.inverseProjectionView(INVERSE_PROJECTION_VIEW).get(MATRIX));
        TerrainFog.params(FOG_PARAMS);
        GL32C.glUniform3f(fogParamsLocation, FOG_PARAMS.x, FOG_PARAMS.y, FOG_PARAMS.z);
    }

    private static void setUp(RenderTarget target) {
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, colourOnlyFramebuffer(target.getColorTextureId(), target.width, target.height));
        GL32C.glViewport(0, 0, target.viewWidth, target.viewHeight);
        GL32C.glDisable(GL32C.GL_DEPTH_TEST);
        GL32C.glDisable(GL32C.GL_CULL_FACE);
        GL32C.glDisable(GL32C.GL_SCISSOR_TEST);
        GL32C.glDepthMask(false);
    }

    private static void save() {
        oldProgram = GL32C.glGetInteger(GL32C.GL_CURRENT_PROGRAM);
        oldVao = GL32C.glGetInteger(GL32C.GL_VERTEX_ARRAY_BINDING);
        oldRead = GL32C.glGetInteger(GL32C.GL_READ_FRAMEBUFFER_BINDING);
        oldDraw = GL32C.glGetInteger(GL32C.GL_DRAW_FRAMEBUFFER_BINDING);
        oldActive = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
        GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, VIEWPORT);
        oldBlend = GL32C.glIsEnabled(GL32C.GL_BLEND);
        oldBlendSrcRgb = GL32C.glGetInteger(GL32C.GL_BLEND_SRC_RGB);
        oldBlendDstRgb = GL32C.glGetInteger(GL32C.GL_BLEND_DST_RGB);
        oldBlendSrcAlpha = GL32C.glGetInteger(GL32C.GL_BLEND_SRC_ALPHA);
        oldBlendDstAlpha = GL32C.glGetInteger(GL32C.GL_BLEND_DST_ALPHA);
        oldDepthTest = GL32C.glIsEnabled(GL32C.GL_DEPTH_TEST);
        oldCull = GL32C.glIsEnabled(GL32C.GL_CULL_FACE);
        oldScissor = GL32C.glIsEnabled(GL32C.GL_SCISSOR_TEST);
        oldDepthMask = GL32C.glGetBoolean(GL32C.GL_DEPTH_WRITEMASK);
        for (int i = 0; i < UNITS; i++) {
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + i);
            TEXTURES[i] = GL32C.glGetInteger(GL32C.GL_TEXTURE_BINDING_2D);
            SAMPLERS[i] = GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, i);
        }
    }

    private static void restore() {
        for (int i = 0; i < UNITS; i++) {
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + i);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, TEXTURES[i]);
            GL33C.glBindSampler(i, SAMPLERS[i]);
        }
        GL32C.glActiveTexture(oldActive);
        GL32C.glUseProgram(oldProgram);
        GL32C.glBindVertexArray(oldVao);
        GL32C.glDepthMask(oldDepthMask);
        GL32C.glBlendFuncSeparate(oldBlendSrcRgb, oldBlendDstRgb, oldBlendSrcAlpha, oldBlendDstAlpha);
        restore(GL32C.GL_BLEND, oldBlend);
        restore(GL32C.GL_DEPTH_TEST, oldDepthTest);
        restore(GL32C.GL_CULL_FACE, oldCull);
        restore(GL32C.GL_SCISSOR_TEST, oldScissor);
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, oldRead);
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, oldDraw);
        GL32C.glViewport(VIEWPORT[0], VIEWPORT[1], VIEWPORT[2], VIEWPORT[3]);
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

    // initializers: link once, set the fixed sampler units, keep every per-frame uniform location

    private static void initializeSky() {
        int linked = link("sky_composite.vsh", "sky_composite.fsh");
        GL32C.glUseProgram(linked);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "CosmicSky"), 0);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "NearDepth"), 1);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "FarDepth"), 2);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "CloudMask"), 3);
        skyHasFarDepth = GL32C.glGetUniformLocation(linked, "HasFarDepth");
        skyFarClearDepth = GL32C.glGetUniformLocation(linked, "FarClearDepth");
        skyHasCloudMask = GL32C.glGetUniformLocation(linked, "HasCloudMask");
        skyCloudChannel = GL32C.glGetUniformLocation(linked, "CloudChannel");
        skyProgram = linked;
    }

    private static void initializeFog() {
        int linked = link("sky_composite.vsh", "terrain_fog.fsh");
        GL32C.glUseProgram(linked);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "Atmosphere"), 0);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "SceneDepth"), 1);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "FarDepth"), 2);
        fogHasFarDepth = GL32C.glGetUniformLocation(linked, "HasFarDepth");
        fogFarClearDepth = GL32C.glGetUniformLocation(linked, "FarClearDepth");
        fogZeroToOne = GL32C.glGetUniformLocation(linked, "ZeroToOne");
        fogFarToScene = GL32C.glGetUniformLocation(linked, "FarToScene");
        fogInverseProjectionView = GL32C.glGetUniformLocation(linked, "InverseProjectionView");
        fogParams = GL32C.glGetUniformLocation(linked, "FogParams");
        fogProgram = linked;
    }

    private static void initializeWeather() {
        int linked = link("sky_composite.vsh", "weather_composite.fsh");
        GL32C.glUseProgram(linked);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "Weather"), 0);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "WeatherDepth"), 1);
        GL32C.glUniform1i(GL32C.glGetUniformLocation(linked, "Atmosphere"), 2);
        weatherHasFog = GL32C.glGetUniformLocation(linked, "HasFog");
        weatherInverseProjectionView = GL32C.glGetUniformLocation(linked, "InverseProjectionView");
        weatherFogParams = GL32C.glGetUniformLocation(linked, "FogParams");
        weatherProgram = linked;
    }

    /** Compiles and links one of this mod's shader pairs; throws with the GL log on failure. */
    static int link(String vertexName, String fragmentName) {
        int vertex = compile(GL32C.GL_VERTEX_SHADER, vertexName);
        int fragment = compile(GL32C.GL_FRAGMENT_SHADER, fragmentName);
        int linked = GL32C.glCreateProgram();
        GL32C.glAttachShader(linked, vertex);
        GL32C.glAttachShader(linked, fragment);
        GL32C.glLinkProgram(linked);
        GL32C.glDeleteShader(vertex);
        GL32C.glDeleteShader(fragment);
        if (GL32C.glGetProgrami(linked, GL32C.GL_LINK_STATUS) == 0) {
            String log = GL32C.glGetProgramInfoLog(linked);
            GL32C.glDeleteProgram(linked);
            throw new IllegalStateException(fragmentName + " link failed: " + log);
        }
        return linked;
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
