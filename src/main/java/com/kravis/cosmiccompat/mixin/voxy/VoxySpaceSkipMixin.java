package com.kravis.cosmiccompat.mixin.voxy;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.DimensionChange;
import com.kravis.cosmiccompat.SpaceDimensions;
import me.cortex.voxy.client.core.VoxyRenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Voxy and Cosmic's space dimensions. Space has no LOD terrain and is drawn entirely by Cosmic.
 * <ul>
 * <li>No renderer is built in space, and no throwaway renderer for the old world during a dimension change
 *     (Oculus' pipeline swap calls LevelRenderer.allChanged while the old level is still set).</li>
 * <li>Space trip: the planet's renderer is kept instead of shut down, and hidden while in space
 *     (voxy$getRenderSystem answers null there, which every Voxy draw and ingest path goes through).
 *     Coming back to the same planet reuses it instead of rebuilding (about 0.25 s). Landing somewhere else shuts
 *     it down and builds a new one as usual.</li>
 * </ul>
 * The voxy$ methods are merged into LevelRenderer by Voxy's own MixinLevelRenderer, so this runs after it (priority 1100).
 */
@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class VoxySpaceSkipMixin {
    @Shadow private ClientLevel level;

    // planet whose renderer is kept during the current space trip
    @Unique private static ResourceLocation cosmicRenderCompat$keptFor;
    // space check cached per dimension key (interned, so holding it keeps no world alive);
    // voxy$getRenderSystem is called many times per frame
    @Unique private ResourceKey<Level> cosmicRenderCompat$checkedDimension;
    @Unique private boolean cosmicRenderCompat$levelIsSpace;

    @Inject(method = "voxy$createRenderer", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$skipWastedRenderer(CallbackInfo ci) {
        if (level == null) return;
        if (DimensionChange.active() && DimensionChange.incomingLevel() != level) {
            ci.cancel();
            return;
        }
        if (!cosmicRenderCompat$inSpace()) {
            // landed: the kept renderer (if any) is in use again, the trip is over
            if (cosmicRenderCompat$keptFor != null && cosmicRenderCompat$keptFor.equals(level.dimension().location())) {
                cosmicRenderCompat$keptFor = null;
            }
            return;
        }
        CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] {} is Cosmic space: Voxy renderer not created",
                level.dimension().location());
        ci.cancel();
    }

    @Inject(method = "voxy$shutdownRenderer", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$keepOverSpaceTrip(CallbackInfo ci) {
        if (!DimensionChange.active() || !(DimensionChange.incomingLevel() instanceof ClientLevel incoming)) return;
        ResourceLocation to = incoming.dimension().location();
        ResourceLocation from = level == null ? null : level.dimension().location();
        boolean intoSpace = SpaceDimensions.isSpace(to.getNamespace(), to.getPath());
        boolean fromSpace = from != null && SpaceDimensions.isSpace(from.getNamespace(), from.getPath());

        if (intoSpace && from != null && !fromSpace) {
            if (!from.equals(cosmicRenderCompat$keptFor)) {
                CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Keeping the Voxy renderer of {} during the space trip", from);
            }
            cosmicRenderCompat$keptFor = from;
            ci.cancel();
            return;
        }
        // still in space (space to space hop), or landing back on the kept planet. Voxy's last check while landing
        // runs after the level already switched, so "from" can already be the planet itself
        boolean landingOnKept = cosmicRenderCompat$keptFor != null && cosmicRenderCompat$keptFor.equals(to)
                && (fromSpace || to.equals(from));
        if ((cosmicRenderCompat$keptFor != null && fromSpace && intoSpace) || landingOnKept) {
            if (fromSpace && !intoSpace) {
                CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Back from space to {}: reusing its Voxy renderer", to);
            }
            ci.cancel();
            return;
        }
        cosmicRenderCompat$keptFor = null;
    }

    @Inject(method = "voxy$getRenderSystem", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$hideInSpace(CallbackInfoReturnable<VoxyRenderSystem> cir) {
        if (cosmicRenderCompat$inSpace()) cir.setReturnValue(null);
    }

    @Unique
    private boolean cosmicRenderCompat$inSpace() {
        ClientLevel current = level;
        if (current == null) return false;
        ResourceKey<Level> dimension = current.dimension();
        if (dimension != cosmicRenderCompat$checkedDimension) {
            cosmicRenderCompat$checkedDimension = dimension;
            ResourceLocation id = dimension.location();
            cosmicRenderCompat$levelIsSpace = SpaceDimensions.isSpace(id.getNamespace(), id.getPath());
        }
        return cosmicRenderCompat$levelIsSpace;
    }
}
