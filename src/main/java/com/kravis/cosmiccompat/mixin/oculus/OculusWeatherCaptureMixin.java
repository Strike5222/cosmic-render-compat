package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.OculusState;
import com.kravis.cosmiccompat.sky.WeatherCapture;
import net.distant.cosmos.core.client.weather.meteor.MeteorRenderHandler;
import net.distant.cosmos.core.client.weather.storm.StormRenderHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Under a shader pack, Cosmic's meteors and tornado funnels are drawn into WeatherCapture's canvas instead of the
 * pack's buffers (see WeatherCapture for why). Without a pack they draw exactly as before.
 */
@Mixin(targets = "net.distant.cosmos.core.client.render.universe.MainRenderer", remap = false)
public abstract class OculusWeatherCaptureMixin {

    @Redirect(method = "afterWeather", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/distant/cosmos/core/client/weather/meteor/MeteorRenderHandler;render()V"))
    private void cosmicRenderCompat$captureMeteors() {
        if (!OculusState.packInUse()) {
            MeteorRenderHandler.render();
            return;
        }
        WeatherCapture.arm();
        try {
            MeteorRenderHandler.render();
        } finally {
            WeatherCapture.finish();
        }
    }

    @Redirect(method = "afterWeather", remap = false, at = @At(value = "INVOKE",
            target = "Lnet/distant/cosmos/core/client/weather/storm/StormRenderHandler;render()V"))
    private void cosmicRenderCompat$captureStorms() {
        if (!OculusState.packInUse()) {
            StormRenderHandler.render();
            return;
        }
        WeatherCapture.arm();
        try {
            StormRenderHandler.render();
        } finally {
            WeatherCapture.finish();
        }
    }
}
