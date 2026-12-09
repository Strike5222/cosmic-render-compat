package com.kravis.cosmiccompat.mixin.soulshade;

import com.kravis.cosmiccompat.SoulTextureSync;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Static-method half of SoulShadeTextureBindMixin: keeps GlStateManager's texture memory in step with
 * Soul Shade's raw texture binds (see SoulTextureSync). Bloom uses GL11/GL13, the rest GL32C.
 */
@Mixin(targets = {
        "net.soul.shade.api.render.soul.SoulRenderer",
        "net.soul.shade.api.shader.post.Fragment",
        "net.soul.shade.api.context.SoulTextureDataRetriever",
        "net.soul.shade.api.utils.BakeUtils",
        "net.soul.shade.impl.client.loader.buffer.shard.model.TextureLoader",
        "net.soul.shade.impl.client.render.bloom.BloomGlState",
        "net.soul.shade.impl.client.render.bloom.BloomMipChain",
        "net.soul.shade.impl.client.render.bloom.SoulBloomRenderer"
}, remap = false)
public abstract class SoulShadeTextureBindStaticMixin {

    @Redirect(method = {"reset", "restoreState", "retrieve", "bakeTexture", "createGLTexture", "restore", "ensure", "renderBloom"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL32C;glActiveTexture(I)V"), require = 0, remap = false)
    private static void cosmicRenderCompat$activeTexture32(int unit) {
        SoulTextureSync.activeTexture(unit);
    }

    @Redirect(method = {"reset", "restoreState", "retrieve", "bakeTexture", "createGLTexture", "restore", "ensure", "renderBloom"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL13;glActiveTexture(I)V"), require = 0, remap = false)
    private static void cosmicRenderCompat$activeTexture13(int unit) {
        SoulTextureSync.activeTexture(unit);
    }

    @Redirect(method = {"reset", "restoreState", "retrieve", "bakeTexture", "createGLTexture", "restore", "ensure", "renderBloom"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL32C;glBindTexture(II)V"), require = 0, remap = false)
    private static void cosmicRenderCompat$bindTexture32(int target, int texture) {
        SoulTextureSync.bindTexture(target, texture);
    }

    @Redirect(method = {"reset", "restoreState", "retrieve", "bakeTexture", "createGLTexture", "restore", "ensure", "renderBloom"},
            at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glBindTexture(II)V"), require = 0, remap = false)
    private static void cosmicRenderCompat$bindTexture11(int target, int texture) {
        SoulTextureSync.bindTexture(target, texture);
    }
}
