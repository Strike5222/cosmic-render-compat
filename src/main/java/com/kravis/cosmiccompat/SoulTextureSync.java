package com.kravis.cosmiccompat;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

/**
 * Soul Shade 1.0.0 binds textures with raw glActiveTexture / glBindTexture and never tells GlStateManager.
 * GlStateManager keeps a per-unit memory of the bound 2D texture and skips a bind it thinks is already done.
 * Embeddium binds its lightmap on unit 1 through GlStateManager, so after a Soul Shade draw (Cosmic's sky)
 * left its own texture on unit 1 the lightmap bind was skipped and terrain read Cosmic's texture as light:
 * low-light faces came out black ("holes in the land"). These replace Soul Shade's raw calls: keep the raw
 * call, then record the same state in GlStateManager so its memory matches the real GL state again.
 * Units 12+ are not tracked by GlStateManager (its array has 12 entries), so those stay raw only.
 */
public final class SoulTextureSync {

    // GlStateManager.TEXTURES has 12 entries (units 0..11)
    private static final int TRACKED_UNITS = 12;

    private SoulTextureSync() {
    }

    public static void activeTexture(int unit) {
        GL13.glActiveTexture(unit);
        int index = unit - GL13.GL_TEXTURE0;
        if (index >= 0 && index < TRACKED_UNITS && RenderSystem.isOnRenderThread()) {
            GlStateManager._activeTexture(unit);
        }
    }

    public static void bindTexture(int target, int texture) {
        GL11.glBindTexture(target, texture);
        // GlStateManager only remembers 2D binds
        if (target != GL11.GL_TEXTURE_2D || !RenderSystem.isOnRenderThread()) return;
        // read the real unit: Soul Shade may have switched it raw (also to units GlStateManager cannot track)
        int unit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        int index = unit - GL13.GL_TEXTURE0;
        if (index < 0 || index >= TRACKED_UNITS) return;
        GlStateManager._activeTexture(unit);
        GlStateManager._bindTexture(texture);
    }
}
