package com.kravis.cosmiccompat;

import net.distant.cosmos.api.universe.Cosmos;
import net.distant.cosmos.api.universe.data.StarScape;

import java.util.Set;

/**
 * Cosmic's space dimensions: a star system's own dimension (or the universe), where Cosmic draws everything
 * itself and a shader pack has nothing to light. A dimension is space when it is some StarScape's own
 * dimension, so systems added by data packs work too. The built-in ones are also listed by name because
 * Oculus builds its pipeline as the level loads, which can be before Cosmic's universe data reaches the client.
 * Not a hot path: called on pipeline creation and dimension change only.
 */
public final class SpaceDimensions {
    private static final Set<String> BUILT_IN = Set.of(
            "cosmos:universe",
            "cosmos:solar_system",
            "cosmos:alpha_centauri",
            "cosmos:b1400_centauri",
            "cosmos:gaia_bh_1"
    );

    private SpaceDimensions() {
    }

    public static boolean isSpace(String namespace, String path) {
        String id = namespace + ":" + path;
        if (BUILT_IN.contains(id)) return true;
        StarScape scape = Cosmos.findStarScapeByDimension(id);
        return scape != null && id.equals(scape.dimensionId);
    }
}
