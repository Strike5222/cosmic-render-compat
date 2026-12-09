package com.kravis.cosmiccompat.mixin.oculus;

import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.targets.RenderTargets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets SkyComposite read a pack colortex (the cloud mask from PackPatches) at the end of the frame. */
@Mixin(value = IrisRenderingPipeline.class, remap = false)
public interface OculusRenderTargetsAccessor {
    @Accessor(value = "renderTargets", remap = false)
    RenderTargets cosmicRenderCompat$renderTargets();
}
