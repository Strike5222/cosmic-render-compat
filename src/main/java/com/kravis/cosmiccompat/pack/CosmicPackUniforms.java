package com.kravis.cosmiccompat.pack;

import com.kravis.cosmiccompat.sky.CosmicLight;
import com.kravis.cosmiccompat.sky.CosmicSky;
import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.data.StarScape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * Values handed to shader packs as extra uniforms (see OculusCosmicUniformsMixin); the pack patches in PackPatches
 * read them. Only call with Oculus installed. No per-frame allocation: the vector is reused.
 */
public final class CosmicPackUniforms {
    // light_color of Cosmic's solar system: packs are tuned for this sun, so other stars tint relative to it
    private static final float SUN_R = 1.2f, SUN_G = 1.1f, SUN_B = 0.8321f;
    private static final float TINT_MIN = 0.25f, TINT_MAX = 2.5f;
    private static final Vector3f TINT = new Vector3f();
    private static final Vector3f SUN_DIRECTION = new Vector3f();

    private CosmicPackUniforms() {
    }

    /** 1 while Cosmic draws the sky, so the pack leaves out its own celestial discs. */
    public static float skyActive() {
        return CosmicSky.ownedUnderPack() ? 1f : 0f;
    }

    /**
     * 1 where the compat layer draws Cosmic's terrain fog over the frame (Cosmic planets other than the overworld),
     * so the pack leaves its own air fog out; 0 elsewhere (the overworld keeps the pack's fog).
     */
    public static float terrainFog() {
        return terrainFogActive() ? 1f : 0f;
    }

    public static boolean terrainFogActive() {
        ClientLevel level = Minecraft.getInstance().level;
        return level != null && level.dimension() != Level.OVERWORLD && CosmicSky.ownedUnderPack();
    }

    /** World-space direction toward Cosmic's sun, or zero to keep the pack's own direction. */
    public static Vector3f sunDirection() {
        return CosmicLight.active() ? CosmicLight.sun(SUN_DIRECTION) : SUN_DIRECTION.zero();
    }

    /** Colour of the current system's star relative to Cosmic's sun, at equal brightness; white when not Cosmic's sky. */
    public static Vector3f sunTint() {
        StarScape scape = CosmicSky.ownedUnderPack() ? Cosmos.getCurrent() : null;
        if (scape == null || scape.lightColor == null) return TINT.set(1f, 1f, 1f);
        Vector3f light = scape.lightColor;
        TINT.set(clamp(light.x / SUN_R), clamp(light.y / SUN_G), clamp(light.z / SUN_B));
        float luminance = TINT.x * 0.2126f + TINT.y * 0.7152f + TINT.z * 0.0722f;
        return luminance > 1e-4f ? TINT.div(luminance) : TINT.set(1f, 1f, 1f);
    }

    private static float clamp(float value) {
        return Math.max(TINT_MIN, Math.min(TINT_MAX, value));
    }
}
