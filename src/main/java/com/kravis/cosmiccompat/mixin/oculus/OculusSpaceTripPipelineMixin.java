package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.DimensionChange;
import com.kravis.cosmiccompat.SpaceDimensions;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.PipelineManager;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Iterator;
import java.util.Map;

/**
 * Oculus destroys every built pipeline on each dimension change, so coming back from Cosmic space rebuilt the
 * whole pack (a frozen frame of about 2 s). Space never uses the pack, so during a dimension change:
 * - going into space: keep the planet's pipeline (skip the destroy);
 * - coming out of space: destroy every pipeline except the destination's, which is then reused.
 * At most one pack pipeline stays built. Shader reloads, pack changes and leaving the world are untouched
 * (DimensionChange is only set inside Minecraft.setLevel).
 */
@Mixin(value = PipelineManager.class, remap = false)
public abstract class OculusSpaceTripPipelineMixin {
    @Shadow(remap = false) @Final private Map<NamespacedId, WorldRenderingPipeline> pipelinesPerDimension;

    @Inject(method = "destroyPipeline", at = @At("HEAD"), cancellable = true, remap = false)
    private void cosmicRenderCompat$keepPipelineOverSpaceTrip(CallbackInfo ci) {
        if (!DimensionChange.active()) return;
        NamespacedId from = Iris.lastDimension;
        NamespacedId to = Iris.getCurrentDimension();
        // Joining a world (nothing built yet): a normal destroy is already a no-op.
        if (from == null || pipelinesPerDimension.isEmpty()) return;
        if (cosmicRenderCompat$isSpace(to)) {
            CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Keeping the shader pipeline of {} during the space trip", from);
            ci.cancel();
            return;
        }
        if (cosmicRenderCompat$isSpace(from)) {
            Iterator<Map.Entry<NamespacedId, WorldRenderingPipeline>> it = pipelinesPerDimension.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<NamespacedId, WorldRenderingPipeline> entry = it.next();
                if (entry.getKey().equals(to)) continue;
                entry.getValue().destroy();
                it.remove();
            }
            CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Back from space to {}: reusing its shader pipeline if still built", to);
            ci.cancel();
        }
    }

    private static boolean cosmicRenderCompat$isSpace(NamespacedId dimension) {
        return dimension != null && SpaceDimensions.isSpace(dimension.getNamespace(), dimension.getName());
    }
}
