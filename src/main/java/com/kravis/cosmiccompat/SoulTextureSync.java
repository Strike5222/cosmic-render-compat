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
 * <p>
 * Speed: a bind must know the real active unit. Asking GL (glGetInteger) on every bind makes the CPU wait for the
 * driver, many times per frame. So the unit Soul Shade last switched to is remembered, and trusted only while
 * GlStateManager's own active unit is still the one it had then. Minecraft, Embeddium and Oculus switch units through
 * GlStateManager, so any switch by them in between is seen and the bind falls back to asking GL.
 */
public final class SoulTextureSync {

    // GlStateManager.TEXTURES has 12 entries (units 0..11)
    private static final int TRACKED_UNITS = 12;

    // unit (GL_TEXTUREn) Soul Shade last switched to, and GlStateManager's active unit right after that switch
    private static int knownUnit;
    private static int stateManagerUnitAtSwitch;
    private static boolean known;

    private SoulTextureSync() {
    }

    public static void activeTexture(int unit) {
        GL13.glActiveTexture(unit);
        if (!RenderSystem.isOnRenderThread()) {
            known = false;
            return;
        }
        int index = unit - GL13.GL_TEXTURE0;
        if (index >= 0 && index < TRACKED_UNITS) GlStateManager._activeTexture(unit);
        knownUnit = unit;
        stateManagerUnitAtSwitch = GlStateManager._getActiveTexture();
        known = true;
    }

    public static void bindTexture(int target, int texture) {
        GL11.glBindTexture(target, texture);
        // GlStateManager only remembers 2D binds
        if (target != GL11.GL_TEXTURE_2D || !RenderSystem.isOnRenderThread()) return;
        int unit = currentUnit();
        int index = unit - GL13.GL_TEXTURE0;
        if (index < 0 || index >= TRACKED_UNITS) return;
        GlStateManager._activeTexture(unit);
        GlStateManager._bindTexture(texture);
    }

    // the real active unit: the remembered one while nobody switched since, else ask GL
    private static int currentUnit() {
        if (known && GlStateManager._getActiveTexture() == stateManagerUnitAtSwitch) return knownUnit;
        known = false;
        return GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    }
}
