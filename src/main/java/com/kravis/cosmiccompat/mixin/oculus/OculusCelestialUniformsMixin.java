package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.sky.CosmicLight;
import net.irisshaders.iris.uniforms.CapturedRenderingState;
import net.irisshaders.iris.uniforms.CelestialUniforms;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Oculus gives packs the vanilla sun/moon (from the time of day). Cosmic's sun follows its own orbit, so pack
 * lighting would come from the wrong place. While Cosmic owns the sky, answer with Cosmic's sun instead:
 * sunPosition / moonPosition / shadowLightPosition in view space (x100, like Oculus), the world-space shadow
 * light, and isDay. Oculus consumes each returned vector at once, so one scratch object per method is safe.
 */
@Mixin(value = CelestialUniforms.class, remap = false)
public abstract class OculusCelestialUniformsMixin {
    @Unique private static final Vector3f cosmicRenderCompat$dir = new Vector3f();
    @Unique private static final Vector4f cosmicRenderCompat$sun = new Vector4f();
    @Unique private static final Vector4f cosmicRenderCompat$moon = new Vector4f();
    @Unique private static final Vector4f cosmicRenderCompat$shadow = new Vector4f();
    @Unique private static final Vector4f cosmicRenderCompat$shadowWorld = new Vector4f();

    @Inject(method = "getSunPosition", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$sun(CallbackInfoReturnable<Vector4f> cir) {
        if (!CosmicLight.active()) return;
        cir.setReturnValue(cosmicRenderCompat$toView(CosmicLight.sun(cosmicRenderCompat$dir), cosmicRenderCompat$sun));
    }

    @Inject(method = "getMoonPosition", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$moon(CallbackInfoReturnable<Vector4f> cir) {
        if (!CosmicLight.active()) return;
        cir.setReturnValue(cosmicRenderCompat$toView(CosmicLight.sun(cosmicRenderCompat$dir).negate(), cosmicRenderCompat$moon));
    }

    @Inject(method = "getShadowLightPosition", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$shadow(CallbackInfoReturnable<Vector4f> cir) {
        if (!CosmicLight.active()) return;
        cir.setReturnValue(cosmicRenderCompat$toView(CosmicLight.shadowLight(cosmicRenderCompat$dir), cosmicRenderCompat$shadow));
    }

    @Inject(method = "getShadowLightPositionInWorldSpace", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$shadowWorld(CallbackInfoReturnable<Vector4f> cir) {
        if (!CosmicLight.active()) return;
        Vector3f light = CosmicLight.shadowLight(cosmicRenderCompat$dir);
        cir.setReturnValue(cosmicRenderCompat$shadowWorld.set(light.x * 100f, light.y * 100f, light.z * 100f, 0f));
    }

    @Inject(method = "isDay", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$isDay(CallbackInfoReturnable<Boolean> cir) {
        if (!CosmicLight.active()) return;
        cir.setReturnValue(CosmicLight.sun(cosmicRenderCompat$dir).y >= 0f);
    }

    @Unique
    private static Vector4f cosmicRenderCompat$toView(Vector3f direction, Vector4f dest) {
        dest.set(direction.x * 100f, direction.y * 100f, direction.z * 100f, 0f);
        return CapturedRenderingState.INSTANCE.getGbufferModelView().transform(dest);
    }
}
