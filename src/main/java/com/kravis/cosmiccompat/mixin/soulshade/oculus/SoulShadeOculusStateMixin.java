package com.kravis.cosmiccompat.mixin.soulshade.oculus;

import com.kravis.cosmiccompat.OculusState;
import net.soul.shade.impl.client.compat.OculusCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Soul Shade 1.0.0 (bundled in Cosmic 0.1.0.3) ships OculusCompat.areShadersEnabled() as a stub that always
 * returns false, so Soul Shade never knows a pack is drawing. Answer with Oculus's real state: a pack
 * pipeline that is built and in use.
 */
@Mixin(value = OculusCompat.class, remap = false)
public abstract class SoulShadeOculusStateMixin {

    @Inject(method = "areShadersEnabled", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$realPackState(CallbackInfoReturnable<Boolean> cir) {
        cir.setReturnValue(OculusState.packInUse());
    }
}
