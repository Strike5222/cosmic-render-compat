package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.mojang.math.Axis;
import net.distant.cosmos.core.client.render.universe.sky.SkySun;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * The light direction shader packs should use: Cosmic's real sun, as published each frame by Cosmic's sky
 * renderer (SkySun, world space, toward the sun). Packs only know one light, so at night the shadow light
 * is the opposite direction (the usual "moon" convention).
 * Only active while Cosmic owns the sky under a pack and Cosmic updated the sun within the last half second.
 */
public final class CosmicLight {
    private static final Set<String> REPORTED = new HashSet<>();
    private static final Matrix4f VANILLA = new Matrix4f();
    private static final Vector3f VANILLA_DIR = new Vector3f();

    private CosmicLight() {
    }

    public static boolean active() {
        return CosmicSky.ownedUnderPack() && SkySun.fresh();
    }

    /** Unit vector toward Cosmic's sun, written into {@code dest}. Call only when {@link #active()}. */
    public static Vector3f sun(Vector3f dest) {
        return dest.set(SkySun.toward()).normalize();
    }

    /** Unit vector toward the pack's single shadow light: the sun by day, its opposite by night. */
    public static Vector3f shadowLight(Vector3f dest) {
        sun(dest);
        return dest.y < 0f ? dest.negate() : dest;
    }

    /**
     * Once per dimension: log how far Cosmic's sun is from the vanilla sun Oculus would have used.
     * Vanilla direction = Oculus's own celestial transform (rotY -90, rotZ sunPathRotation, rotX skyAngle).
     */
    public static void reportOnce(Vector3f cosmicSun, float sunPathRotation) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        String dimension = client.level.dimension().location().toString();
        if (!REPORTED.add(dimension)) return;
        float skyAngle = client.level.getTimeOfDay(client.getFrameTime());
        VANILLA.identity()
                .rotate(Axis.YP.rotationDegrees(-90f))
                .rotate(Axis.ZP.rotationDegrees(sunPathRotation))
                .rotate(Axis.XP.rotationDegrees(skyAngle * 360f));
        VANILLA.transformDirection(VANILLA_DIR.set(0f, 1f, 0f)).normalize();
        float degrees = (float) Math.toDegrees(Math.acos(Math.max(-1f, Math.min(1f, VANILLA_DIR.dot(cosmicSun)))));
        CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Shader light follows Cosmic's sun in {} (vanilla sun was {} degrees off)",
                dimension, Math.round(degrees));
    }
}
