package com.kravis.cosmiccompat.mixin.voxy;

import com.kravis.cosmiccompat.LodCrackFill;
import me.cortex.voxy.client.core.gl.shader.ShaderLoader;
import me.cortex.voxy.client.core.rendering.section.backend.mdic.MDICSectionRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Voxy terrain: close the 1-pixel vanilla/LOD seam (the white chunk-edge dashes). See LodCrackFill.
 * Patches the land shader source when Voxy builds it, and binds the vanilla depth for the terrain draws.
 */
@Mixin(value = MDICSectionRenderer.class, remap = false)
public abstract class VoxyCrackFillMixin {
    @Redirect(method = "<init>", remap = false, at = @At(value = "INVOKE",
            target = "Lme/cortex/voxy/client/core/gl/shader/ShaderLoader;parse(Ljava/lang/String;)Ljava/lang/String;"))
    private String cosmicRenderCompat$patchQuads(String id) {
        String source = ShaderLoader.parse(id);
        return "voxy:lod/gl46/quads.frag".equals(id) ? LodCrackFill.patchShader(source) : source;
    }

    @Inject(method = "bindRenderingBuffers", at = @At("TAIL"), remap = false)
    private void cosmicRenderCompat$bindVanillaDepth(CallbackInfo ci) {
        LodCrackFill.bind();
    }

    // renderTerrain serves the opaque and temporal draws; translucent binds on its own
    @Inject(method = {"renderTerrain", "renderTranslucent"}, at = @At("TAIL"), remap = false)
    private void cosmicRenderCompat$restoreUnit(CallbackInfo ci) {
        LodCrackFill.restore();
    }
}
