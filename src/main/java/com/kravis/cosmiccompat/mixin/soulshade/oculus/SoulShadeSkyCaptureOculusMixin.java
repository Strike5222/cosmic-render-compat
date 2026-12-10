package com.kravis.cosmiccompat.mixin.soulshade.oculus;

import com.kravis.cosmiccompat.sky.CosmicSky;
import com.kravis.cosmiccompat.sky.SkyCapture;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.IEventBus;
import net.soul.shade.api.events.ShadeRenderEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Cosmic draws its whole sky (stars, planets, moon, sun, atmosphere colour) when Soul Shade posts its
 * AFTER_SKY level event. Under a shader pack, the pack later repaints every sky pixel, so that draw is
 * sent into SkyCapture's canvas instead; SkyComposite puts it back at the end of the frame.
 * Every other stage, and AFTER_SKY without a pack or without a Cosmic sky, posts exactly as before.
 */
@Mixin(targets = "net.soul.shade.api.events.ShadeRenderEventDispatcher", remap = false)
public abstract class SoulShadeSkyCaptureOculusMixin {

    @Redirect(
            method = "onRenderLevelStage",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/eventbus/api/IEventBus;post(Lnet/minecraftforge/eventbus/api/Event;)Z"),
            remap = false
    )
    private static boolean cosmicRenderCompat$captureCosmicSky(IEventBus bus, Event event) {
        if (event instanceof ShadeRenderEvent.Level level
                && level.getStage() == ShadeRenderEvent.Level.Stage.AFTER_SKY
                && CosmicSky.ownedUnderPack()) {
            boolean drew = false;
            SkyCapture.begin();
            try {
                boolean cancelled = bus.post(event);
                drew = true;
                return cancelled;
            } finally {
                SkyCapture.end(drew);
            }
        }
        return bus.post(event);
    }
}
