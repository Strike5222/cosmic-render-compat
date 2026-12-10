package com.kravis.cosmiccompat.sky;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL32C;
import org.lwjgl.opengl.GL33C;

import java.nio.ByteBuffer;

/**
 * The GL state this mod's full-screen passes change, saved before them and put back after them, so the pack,
 * Minecraft and GlStateManager see the state they left. Reused: one instance per caller, no per-frame allocation.
 * Every query here makes the CPU wait for the driver, so save once around all passes of a frame, not per pass.
 */
final class GlStateSnapshot {
    private final int units;
    private final int[] textures;
    private final int[] samplers;
    private final int[] viewport = new int[4];
    private final ByteBuffer colourMask = BufferUtils.createByteBuffer(16);
    private int program;
    private int vao;
    private int readFramebuffer;
    private int drawFramebuffer;
    private int activeTexture;
    private int blendSrcRgb;
    private int blendDstRgb;
    private int blendSrcAlpha;
    private int blendDstAlpha;
    private int depthFunc;
    private boolean blend;
    private boolean depthTest;
    private boolean depthMask;
    private boolean cull;
    private boolean scissor;

    /** @param units texture units 0..units-1 whose 2D texture and sampler are saved */
    GlStateSnapshot(int units) {
        this.units = units;
        this.textures = new int[units];
        this.samplers = new int[units];
    }

    void save() {
        program = GL32C.glGetInteger(GL32C.GL_CURRENT_PROGRAM);
        vao = GL32C.glGetInteger(GL32C.GL_VERTEX_ARRAY_BINDING);
        readFramebuffer = GL32C.glGetInteger(GL32C.GL_READ_FRAMEBUFFER_BINDING);
        drawFramebuffer = GL32C.glGetInteger(GL32C.GL_DRAW_FRAMEBUFFER_BINDING);
        activeTexture = GL32C.glGetInteger(GL32C.GL_ACTIVE_TEXTURE);
        GL32C.glGetIntegerv(GL32C.GL_VIEWPORT, viewport);
        blend = GL32C.glIsEnabled(GL32C.GL_BLEND);
        blendSrcRgb = GL32C.glGetInteger(GL32C.GL_BLEND_SRC_RGB);
        blendDstRgb = GL32C.glGetInteger(GL32C.GL_BLEND_DST_RGB);
        blendSrcAlpha = GL32C.glGetInteger(GL32C.GL_BLEND_SRC_ALPHA);
        blendDstAlpha = GL32C.glGetInteger(GL32C.GL_BLEND_DST_ALPHA);
        depthTest = GL32C.glIsEnabled(GL32C.GL_DEPTH_TEST);
        depthFunc = GL32C.glGetInteger(GL32C.GL_DEPTH_FUNC);
        depthMask = GL32C.glGetBoolean(GL32C.GL_DEPTH_WRITEMASK);
        cull = GL32C.glIsEnabled(GL32C.GL_CULL_FACE);
        scissor = GL32C.glIsEnabled(GL32C.GL_SCISSOR_TEST);
        GL32C.glGetBooleanv(GL32C.GL_COLOR_WRITEMASK, colourMask);
        for (int i = 0; i < units; i++) {
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + i);
            textures[i] = GL32C.glGetInteger(GL32C.GL_TEXTURE_BINDING_2D);
            samplers[i] = GL33C.glGetIntegeri(GL33C.GL_SAMPLER_BINDING, i);
        }
    }

    void restore() {
        for (int i = 0; i < units; i++) {
            GL32C.glActiveTexture(GL32C.GL_TEXTURE0 + i);
            GL32C.glBindTexture(GL32C.GL_TEXTURE_2D, textures[i]);
            GL33C.glBindSampler(i, samplers[i]);
        }
        GL32C.glActiveTexture(activeTexture);
        GL32C.glUseProgram(program);
        GL32C.glBindVertexArray(vao);
        GL32C.glColorMask(colourMask.get(0) != 0, colourMask.get(1) != 0, colourMask.get(2) != 0, colourMask.get(3) != 0);
        GL32C.glDepthFunc(depthFunc);
        GL32C.glDepthMask(depthMask);
        GL32C.glBlendFuncSeparate(blendSrcRgb, blendDstRgb, blendSrcAlpha, blendDstAlpha);
        set(GL32C.GL_BLEND, blend);
        set(GL32C.GL_DEPTH_TEST, depthTest);
        set(GL32C.GL_CULL_FACE, cull);
        set(GL32C.GL_SCISSOR_TEST, scissor);
        GL32C.glBindFramebuffer(GL32C.GL_READ_FRAMEBUFFER, readFramebuffer);
        GL32C.glBindFramebuffer(GL32C.GL_DRAW_FRAMEBUFFER, drawFramebuffer);
        GL32C.glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
    }

    private static void set(int capability, boolean enabled) {
        if (enabled) GL32C.glEnable(capability);
        else GL32C.glDisable(capability);
    }
}
