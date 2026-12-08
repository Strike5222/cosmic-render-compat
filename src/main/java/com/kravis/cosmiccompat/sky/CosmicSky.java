package com.kravis.cosmiccompat.sky;

import com.kravis.cosmiccompat.OculusState;
import net.distant.cosmos.core.client.render.universe.sky.SkySettings;

/**
 * Who draws the sky. Cosmic owns it whenever a shader pack is drawing AND Cosmic has a sky for this level
 * (its own "Custom Skybox" setting, bound per level). The pack keeps lighting, shadows, water and the rest.
 * Only call with Oculus installed.
 */
public final class CosmicSky {
    private CosmicSky() {
    }

    public static boolean ownedUnderPack() {
        return OculusState.packInUse() && SkySettings.skybox();
    }
}
