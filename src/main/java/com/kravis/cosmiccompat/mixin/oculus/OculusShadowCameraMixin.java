package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.sky.CosmicLight;
import com.mojang.blaze3d.vertex.PoseStack;
import net.irisshaders.iris.shadows.ShadowMatrices;
import net.irisshaders.iris.shadows.ShadowRenderer;
import net.irisshaders.iris.uniforms.CameraUniforms;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Changing the light uniforms is not enough: the shadow map is rendered from a camera that Oculus aims with
 * the vanilla sun angle. While Cosmic owns the sky, aim that camera along Cosmic's shadow light instead,
 * then snap it to Oculus's shadow grid exactly like Oculus does (keeps shadow edges from crawling).
 */
@Mixin(value = ShadowRenderer.class, remap = false)
public abstract class OculusShadowCameraMixin {
    @Unique private static final Vector3f cosmicRenderCompat$light = new Vector3f();
    @Unique private static final Vector3f cosmicRenderCompat$look = new Vector3f();
    @Unique private static final Vector3f cosmicRenderCompat$up = new Vector3f();

    @Inject(method = "createShadowModelView", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$aimAtCosmicSun(float sunPathRotation, float intervalSize,
                                                          CallbackInfoReturnable<PoseStack> cir) {
        if (!CosmicLight.active()) return;
        Vector3f light = CosmicLight.shadowLight(cosmicRenderCompat$light);
        CosmicLight.reportOnce(CosmicLight.sun(cosmicRenderCompat$look), sunPathRotation);

        // Any up vector not parallel to the light works; the grid snap below removes the roll.
        if (Math.abs(light.z) < 0.99f) cosmicRenderCompat$up.set(0f, 0f, 1f);
        else cosmicRenderCompat$up.set(0f, 1f, 0f);
        PoseStack pose = new PoseStack();
        pose.last().pose().translation(0f, 0f, -100f)
                .lookAlong(cosmicRenderCompat$look.set(light).negate(), cosmicRenderCompat$up);
        pose.last().normal().set(pose.last().pose());

        Vector3d camera = CameraUniforms.getUnshiftedCameraPosition();
        ShadowMatrices.snapModelViewToGrid(pose, intervalSize, camera.x, camera.y, camera.z);
        cir.setReturnValue(pose);
    }
}
