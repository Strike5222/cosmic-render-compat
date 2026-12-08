package com.kravis.cosmiccompat.mixin.voxy;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.DimensionChange;
import com.kravis.cosmiccompat.SpaceDimensions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Two wasted Voxy renderer builds (each ~0.25 s, 4 GB geometry capacity reserved):
 * 1. Cosmic's space dimensions hold no LOD terrain and are drawn entirely by Cosmic, yet Voxy built its renderer there.
 * 2. On every dimension change Oculus swaps its pipeline before LevelRenderer.setLevel runs, which calls
 *    LevelRenderer.allChanged while the OLD level is still set. Voxy then builds a renderer for the old world and
 *    throws it away a moment later in setLevel. Skip any build during Minecraft.setLevel that is not for the
 *    incoming level; the build for the incoming level (from setLevel's own allChanged) still happens.
 * voxy$createRenderer is merged into LevelRenderer by Voxy's own MixinLevelRenderer, so this mixin runs after it
 * (priority 1100).
 */
@Mixin(value = LevelRenderer.class, priority = 1100)
public abstract class VoxySpaceSkipMixin {
    @Shadow private ClientLevel level;

    @Inject(method = "voxy$createRenderer", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$skipWastedRenderer(CallbackInfo ci) {
        if (level == null) return;
        if (DimensionChange.active() && DimensionChange.incomingLevel() != level) {
            ci.cancel();
            return;
        }
        var id = level.dimension().location();
        if (!SpaceDimensions.isSpace(id.getNamespace(), id.getPath())) return;
        CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] {} is Cosmic space: Voxy renderer not created", id);
        ci.cancel();
    }
}
