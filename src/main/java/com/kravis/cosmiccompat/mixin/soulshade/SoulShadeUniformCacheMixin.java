package com.kravis.cosmiccompat.mixin.soulshade;

import net.soul.shade.api.shader.core.SoulShader;
import net.soul.shade.api.shader.post.SoulPostShader;
import net.soul.shade.impl.client.uniform.SoulUniformUploader;
import org.lwjgl.opengl.GL32C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Soul Shade 1.0.0 bug: SoulUniformUploader caches uniform locations by GL program number and nothing ever
 * clears that cache. On a resource reload every Soul Shade program is deleted and recompiled, and OpenGL
 * may hand the new program the SAME number, so the old (wrong) locations are reused. Uniforms such as the
 * model matrix then go to the wrong slots and Cosmic's sky planets (Venus, the moon, ...) vanish after F3+T.
 * Clear that program's cached locations when Soul Shade deletes it.
 */
@Mixin(value = {SoulShader.class, SoulPostShader.class}, remap = false)
public abstract class SoulShadeUniformCacheMixin {

    @Redirect(method = "cleanup", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL32C;glDeleteProgram(I)V"), remap = false)
    private void cosmicRenderCompat$forgetDeletedProgram(int program) {
        SoulUniformUploader.clearCache(program);
        GL32C.glDeleteProgram(program);
    }
}
