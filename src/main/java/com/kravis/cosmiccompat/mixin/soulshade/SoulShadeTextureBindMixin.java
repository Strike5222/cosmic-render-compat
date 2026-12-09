package com.kravis.cosmiccompat.mixin.soulshade;

import com.kravis.cosmiccompat.SoulTextureSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps GlStateManager's texture memory in step with Soul Shade's raw texture binds (see SoulTextureSync).
 * This class covers Soul Shade's instance methods; SoulShadeTextureBindStaticMixin covers its static ones
 * (a redirect handler must match the target method's static-ness).
 */
@Mixin(targets = {
        "net.soul.shade.impl.client.texture.SoulTextureManager",
        "net.soul.shade.impl.client.texture.SoulTextureCacheKey",
        "net.soul.shade.api.frame.buffer.SoulFBO",
        "net.soul.shade.api.frame.buffer.SoulFBOCubeMap"
}, remap = false)
public abstract class SoulShadeTextureBindMixin {

    @Redirect(method = {"bindDirectTexture", "bindSampler", "bindTexture", "unbindTexture", "bind",
            "create1DArrayTexture", "create1DTexture", "create2DArrayTexture", "create2DTexture", "create3DTexture",
            "createCubeTexture", "applySamplerUpdates", "createColorTexture", "createDepthTexture",
            "createColorCubeMap", "createDepthCubeMap", "update"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL32C;glActiveTexture(I)V"), require = 0, remap = false)
    private void cosmicRenderCompat$activeTexture(int unit) {
        SoulTextureSync.activeTexture(unit);
    }

    @Redirect(method = {"bindDirectTexture", "bindSampler", "bindTexture", "unbindTexture", "bind",
            "create1DArrayTexture", "create1DTexture", "create2DArrayTexture", "create2DTexture", "create3DTexture",
            "createCubeTexture", "applySamplerUpdates", "createColorTexture", "createDepthTexture",
            "createColorCubeMap", "createDepthCubeMap", "update"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL32C;glBindTexture(II)V"), require = 0, remap = false)
    private void cosmicRenderCompat$bindTexture(int target, int texture) {
        SoulTextureSync.bindTexture(target, texture);
    }
}
