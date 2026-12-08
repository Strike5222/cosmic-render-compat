package com.kravis.cosmiccompat.mixin;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets SkyCapture swap Minecraft's main target for the sky canvas for the length of Cosmic's sky draw. */
@Mixin(Minecraft.class)
public interface MinecraftMainTargetAccessor {
    @Mutable
    @Accessor("mainRenderTarget")
    void cosmicRenderCompat$setMainRenderTarget(RenderTarget target);
}
