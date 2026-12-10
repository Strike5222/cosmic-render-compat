package com.kravis.cosmiccompat.mixin.soulshade.oculus;

import com.kravis.cosmiccompat.sky.WeatherCapture;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * While WeatherCapture is drawing, keep the canvas alpha usable for the final composite: additive draws must not
 * add coverage, all others use "over" alpha. The colour factors are never changed. Outside a capture: untouched.
 */
@Mixin(targets = "net.soul.shade.api.render.soul.SoulRenderer", remap = false)
public abstract class SoulShadeCaptureBlendOculusMixin {

    // the capture starts at the first real draw, so armed frames without weather cost nothing
    @Inject(method = {"render", "renderInstanced"}, remap = false, require = 0, at = @At("HEAD"))
    private static void cosmicRenderCompat$startCapture(CallbackInfoReturnable<Boolean> cir) {
        WeatherCapture.beforeDraw();
    }

    @Redirect(method = "applyBlendMode", remap = false, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;blendFunc(II)V"))
    private static void cosmicRenderCompat$blendFunc(int src, int dst) {
        if (!WeatherCapture.active()) {
            RenderSystem.blendFunc(src, dst);
            return;
        }
        RenderSystem.blendFuncSeparate(src, dst, WeatherCapture.alphaSrc(dst), WeatherCapture.alphaDst(dst));
    }

    @Redirect(method = "applyBlendMode", remap = false, require = 0, at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;blendFuncSeparate(IIII)V"))
    private static void cosmicRenderCompat$blendFuncSeparate(int srcRgb, int dstRgb, int srcAlpha, int dstAlpha) {
        if (!WeatherCapture.active()) {
            RenderSystem.blendFuncSeparate(srcRgb, dstRgb, srcAlpha, dstAlpha);
            return;
        }
        RenderSystem.blendFuncSeparate(srcRgb, dstRgb, WeatherCapture.alphaSrc(dstRgb), WeatherCapture.alphaDst(dstRgb));
    }
}
