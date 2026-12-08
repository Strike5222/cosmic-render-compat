package com.kravis.cosmiccompat;

/**
 * True only while Minecraft.setLevel runs, i.e. while the player changes dimension or joins a world.
 * Oculus destroys all its pipelines from inside that call; anywhere else (shader reload, pack change,
 * leaving the world) a destroy must stay a full destroy. Set by MinecraftDimensionChangeMixin.
 */
public final class DimensionChange {
    private static boolean active;
    private static Object incomingLevel;

    private DimensionChange() {
    }

    public static boolean active() {
        return active;
    }

    /** The ClientLevel being switched to; null outside setLevel (cleared so the old level is never held). */
    public static Object incomingLevel() {
        return incomingLevel;
    }

    public static void set(boolean value, Object level) {
        active = value;
        incomingLevel = value ? level : null;
    }
}
