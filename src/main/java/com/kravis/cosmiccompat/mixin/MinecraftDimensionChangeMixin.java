package com.kravis.cosmiccompat.mixin;

import com.kravis.cosmiccompat.DimensionChange;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Marks the span of Minecraft.setLevel so the space-trip pipeline keeper knows a dimension change is happening. */
@Mixin(Minecraft.class)
public abstract class MinecraftDimensionChangeMixin {

    @Inject(method = "setLevel", at = @At("HEAD"))
    private void cosmicRenderCompat$beginLevelChange(ClientLevel level, CallbackInfo ci) {
        DimensionChange.set(true, level);
    }

    @Inject(method = "setLevel", at = @At("RETURN"))
    private void cosmicRenderCompat$endLevelChange(ClientLevel level, CallbackInfo ci) {
        DimensionChange.set(false, null);
    }
}
