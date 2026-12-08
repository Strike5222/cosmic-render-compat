package com.kravis.cosmiccompat;

import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/**
 * Client-side glue between Cosmic Horizons (with its bundled Soul Shade), Oculus, Embeddium and Voxy.
 * Most work is done by mixins; see cosmic_render_compat.mixins.json and CompatMixinPlugin.
 * Cosmic-side bugs are fixed in Cosmic's own source, not here.
 */
@Mod(CosmicRenderCompat.MOD_ID)
public final class CosmicRenderCompat {
    public static final String MOD_ID = "cosmic_render_compat";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CosmicRenderCompat() {
        LOGGER.info("[Cosmic Render Compat] Loaded");
        if (FMLEnvironment.dist == Dist.CLIENT && ModList.get().isLoaded("oculus") && ModList.get().isLoaded("voxy")) {
            try {
                com.kravis.cosmiccompat.sky.LodFlareDepth.register();
            } catch (LinkageError olderCosmic) {
                LOGGER.warn("[Cosmic Render Compat] This Cosmic Horizons has no LodOcclusion hook: "
                        + "the lens flare can show through Voxy terrain under shader packs");
            }
        }
    }
}
