package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.pack.PackPatches;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.nio.file.Path;

/** Every pack file Oculus reads goes through IncludeGraph.readFile: hand it to PackPatches on the way out. */
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeGraph", remap = false)
public abstract class OculusPackPatchMixin {

    @Inject(method = "readFile", at = @At("RETURN"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$patchPackFile(Path path, CallbackInfoReturnable<String> cir) {
        String source = cir.getReturnValue();
        String patched = PackPatches.apply(path.toString(), source);
        if (patched != source) cir.setReturnValue(patched);
    }
}
