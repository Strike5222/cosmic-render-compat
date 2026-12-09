package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.pack.PackPatches;
import net.irisshaders.iris.Iris;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Before Oculus (re)loads a pack and reads its files, forget the patches of the pack loaded before. */
@Mixin(value = Iris.class, remap = false)
public abstract class OculusPackLoadMixin {

    @Inject(method = "loadShaderpack", at = @At("HEAD"), remap = false)
    private static void cosmicRenderCompat$forgetPatches(CallbackInfo ci) {
        PackPatches.reset();
    }
}
