package com.kravis.cosmiccompat.mixin.soulshade.oculus;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.PackCompile;
import net.soul.shade.api.storage.shader.mixin.SoulShaderMixinStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Soul Shade rewrites every shader compiled through Minecraft's path (ProgramShaderMixinInjector). Oculus
 * compiles a pack's programs through that same path, so Soul Shade's edits land inside pack code and the pack
 * fails to build. Soul Shade skips all rewriting when SoulShaderMixinStorage.size() is 0, so report 0 only
 * while Oculus is building a pack (PackCompile). Minecraft's own shaders keep Soul Shade's edits at all times,
 * exactly as with shaders off, which Cosmic needs wherever the pack is not drawing (space, shaders off).
 * Only the no-argument size() is gated; size(String) (per-shader count, used by the editor) is left alone.
 */
@Mixin(value = SoulShaderMixinStorage.class, remap = false)
public abstract class SoulShadeShaderRewriteGateMixin {
    private static final AtomicBoolean REPORTED = new AtomicBoolean();

    @Inject(method = "size()I", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$noRewriteInPackCode(CallbackInfoReturnable<Integer> cir) {
        if (!PackCompile.active()) return;

        if (REPORTED.compareAndSet(false, true)) {
            CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Oculus is building a pack: Soul Shade leaves the pack's shader sources unedited");
        }
        cir.setReturnValue(0);
    }
}
