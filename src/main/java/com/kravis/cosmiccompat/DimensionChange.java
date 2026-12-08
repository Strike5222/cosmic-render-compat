package com.kravis.cosmiccompat;

/**
 * True only while Minecraft.setLevel runs, i.e. while the player changes dimension or joins a world.
 * Oculus destroys all its pipelines from inside that call; anywhere else (shader reload, pack change,
 * leaving the world) a destroy must stay a full destroy. Set by MinecraftDimensionChangeMixin.
 */
public final class DimensionChange {
    private static boolean active;

    private DimensionChange() {
    }

    public static boolean active() {
        return active;
    }

    public static void set(boolean value) {
        active = value;
    }
}
