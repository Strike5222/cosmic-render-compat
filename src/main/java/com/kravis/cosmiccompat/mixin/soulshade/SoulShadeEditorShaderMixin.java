package com.kravis.cosmiccompat.mixin.soulshade;

import net.soul.shade.impl.client.pipeline.shader.compiler.SoulShaderCompiler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Soul Shade's editor shader shade:soul/shaders/core/imgui/default.fsh (used by the imgui/default and
 * imgui/animation programs) calls normalize() on an ivec3 bone id. GLSL has no integer overload, so strict
 * drivers (NVIDIA: "ambiguous overloaded function reference normalize(ivec3)") reject both programs.
 * Cast to vec3 before normalizing. Only that exact expression is touched.
 */
@Mixin(value = SoulShaderCompiler.class, remap = false)
public abstract class SoulShadeEditorShaderMixin {
    private static final String BROKEN = "normalize(fs_in.boneid.xyz)";
    private static final String FIXED = "normalize(vec3(fs_in.boneid.xyz))";

    @ModifyVariable(method = "compileStage", at = @At("HEAD"), argsOnly = true, remap = false)
    private String cosmicRenderCompat$floatBoneId(String source) {
        return source != null && source.contains(BROKEN) ? source.replace(BROKEN, FIXED) : source;
    }
}
