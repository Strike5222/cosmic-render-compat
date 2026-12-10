package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.pack.CosmicPackUniforms;
import net.irisshaders.iris.gl.uniform.FloatSupplier;
import net.irisshaders.iris.gl.uniform.UniformHolder;
import net.irisshaders.iris.gl.uniform.UniformUpdateFrequency;
import net.irisshaders.iris.shaderpack.IdMap;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.uniforms.CommonUniforms;
import net.irisshaders.iris.uniforms.FrameUpdateNotifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds Cosmic's values to the uniforms every pack program can read (only programs that declare them use them;
 * the declarations come from PackPatches).
 */
@Mixin(value = CommonUniforms.class, remap = false)
public abstract class OculusCosmicUniformsMixin {

    @Inject(method = "addNonDynamicUniforms", at = @At("TAIL"), remap = false)
    private static void cosmicRenderCompat$addCosmicUniforms(UniformHolder uniforms, IdMap idMap, PackDirectives directives,
                                                            FrameUpdateNotifier updateNotifier, CallbackInfo ci) {
        uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "cosmicSkyActive", (FloatSupplier) CosmicPackUniforms::skyActive);
        uniforms.uniform1f(UniformUpdateFrequency.PER_FRAME, "cosmicTerrainFog", (FloatSupplier) CosmicPackUniforms::terrainFog);
        uniforms.uniform3f(UniformUpdateFrequency.PER_FRAME, "cosmicSunTint", CosmicPackUniforms::sunTint);
        uniforms.uniform3f(UniformUpdateFrequency.PER_FRAME, "cosmicSunDirection", CosmicPackUniforms::sunDirection);
    }
}
