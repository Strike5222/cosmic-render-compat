package com.kravis.cosmiccompat;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Client-side glue between Cosmic Horizons (with its bundled Soul Shade), Oculus, Embeddium and Voxy.
 * All work is done by mixins; see cosmic_render_compat.mixins.json and CompatMixinPlugin.
 * Cosmic-side bugs are fixed in Cosmic's own source, not here.
 */
@Mod(CosmicRenderCompat.MOD_ID)
public final class CosmicRenderCompat {
    public static final String MOD_ID = "cosmic_render_compat";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CosmicRenderCompat() {
        LOGGER.info("[Cosmic Render Compat] Loaded");
    }
}
