package com.kravis.cosmiccompat.mixin.soulshade.oculus;

import com.kravis.cosmiccompat.OculusState;
import net.soul.shade.api.events.ShadeRenderEvent;
import net.soul.shade.impl.client.render.bloom.SoulBloomRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Soul Shade adds its bloom onto Minecraft's main target at the AFTER_LEVEL stage. Under a shader pack that
 * target already holds the pack's finished, tone-mapped frame, so the extra bloom washes the sky out to white.
 * Bloom (glow) belongs to the pack in the agreed split, so skip Soul Shade's while a pack is drawing.
 * Without a pack, Soul Shade's bloom runs exactly as before.
 */
@Mixin(value = SoulBloomRenderer.class, remap = false)
public abstract class SoulShadeBloomOculusMixin {

    @Inject(method = "renderLevel", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$packOwnsBloom(ShadeRenderEvent.Level event, CallbackInfo ci) {
        if (OculusState.packInUse()) ci.cancel();
    }
}
