package com.kravis.cosmiccompat.mixin.oculus;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.preprocessor.GlslPreprocessor;
import com.mojang.blaze3d.shaders.Program;
import net.irisshaders.iris.gl.shader.ShaderCompileException;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.io.InputStream;

/**
 * Oculus 1.8.0 bug: its MixinProgram.iris$causeException calls cir.cancel() on an injector that is not
 * cancellable, so Mixin throws "The call ... is not cancellable" and the real GLSL error is lost.
 * This runs first (priority 900 < Oculus's 1000) at the same point and throws the exception Oculus meant
 * to throw: a ShaderCompileException carrying the OpenGL info log. Oculus's pack loader already handles
 * that exception, so the log now names the real shader line instead of a Mixin error.
 */
@Mixin(value = Program.class, priority = 900)
public abstract class OculusShaderErrorMixin {

    @Inject(
            method = "compileShaderInternal",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/mojang/blaze3d/platform/GlStateManager;glGetShaderInfoLog(II)Ljava/lang/String;"
            ),
            locals = LocalCapture.CAPTURE_FAILHARD
    )
    private static void cosmicRenderCompat$throwRealShaderError(Program.Type type, String name, InputStream stream,
                                                                String sourceName, GlslPreprocessor preprocessor,
                                                                CallbackInfoReturnable<Integer> cir,
                                                                String source, int shaderId) {
        throw new ShaderCompileException(name + type.getExtension(), GlStateManager.glGetShaderInfoLog(shaderId, 32768));
    }
}
