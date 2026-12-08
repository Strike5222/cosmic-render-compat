package com.kravis.cosmiccompat.mixin.voxy;

import com.kravis.cosmiccompat.SpaceDimensions;
import me.cortex.voxy.common.world.service.VoxelIngestService;
import me.cortex.voxy.commonImpl.WorldIdentifier;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * No Voxy renderer runs in Cosmic space (VoxySpaceSkipMixin), so LOD data for space chunks is never drawn. Without
 * this, Voxy still opened a world engine for the space dimension and saved LOD data for every loaded space chunk.
 * Skip the ingest for chunks of a space dimension.
 */
@Mixin(value = VoxelIngestService.class, remap = false)
public abstract class VoxySpaceIngestSkipMixin {
    @Inject(method = "tryIngestChunk", at = @At("HEAD"), cancellable = true, remap = false)
    private static void cosmicRenderCompat$noIngestInSpace(WorldIdentifier worldId, LevelChunk chunk,
                                                           CallbackInfoReturnable<Boolean> cir) {
        var id = chunk.getLevel().dimension().location();
        if (SpaceDimensions.isSpace(id.getNamespace(), id.getPath())) cir.setReturnValue(false);
    }
}
