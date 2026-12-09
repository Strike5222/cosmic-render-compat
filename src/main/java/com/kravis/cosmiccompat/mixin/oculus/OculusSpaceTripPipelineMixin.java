package com.kravis.cosmiccompat.mixin.oculus;

import com.kravis.cosmiccompat.CosmicRenderCompat;
import com.kravis.cosmiccompat.DimensionChange;
import com.kravis.cosmiccompat.SpaceDimensions;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.pipeline.PipelineManager;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.irisshaders.iris.shaderpack.materialmap.NamespacedId;
import net.irisshaders.iris.shaderpack.materialmap.WorldRenderingSettings;
import it.unimi.dsi.fastutil.objects.Object2IntFunction;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import org.spongepowered.asm.mixin.Unique;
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
 * A pipeline only writes its terrain settings (extended vertex format, block ids, AO, ...) into
 * WorldRenderingSettings when it is built. The no-shader pipeline built for space overwrites them, so they are saved
 * going into space and written back when the planet's pipeline is reused; without that, the chunks rebuilt after
 * landing lacked the pack's block data and near terrain was shaded as the wrong material.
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
            if (!cosmicRenderCompat$isSpace(from)) cosmicRenderCompat$saveSettings();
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
            if (pipelinesPerDimension.containsKey(to)) cosmicRenderCompat$restoreSettings();
            CosmicRenderCompat.LOGGER.info("[Cosmic Render Compat] Back from space to {}: reusing its shader pipeline if still built", to);
            ci.cancel();
        }
    }

    // the planet pack's terrain settings, saved going into space
    @Unique private static boolean cosmicRenderCompat$saved;
    @Unique private static Object2IntMap<BlockState> cosmicRenderCompat$blockStateIds;
    @Unique private static Map<Holder.Reference<Block>, ChunkRenderTypeSet> cosmicRenderCompat$blockTypeIds;
    @Unique private static Object2IntFunction<NamespacedId> cosmicRenderCompat$entityIds;
    @Unique private static Object2IntFunction<NamespacedId> cosmicRenderCompat$itemIds;
    @Unique private static float cosmicRenderCompat$ambientOcclusionLevel;
    @Unique private static boolean cosmicRenderCompat$disableDirectionalShading;
    @Unique private static boolean cosmicRenderCompat$useSeparateAo;
    @Unique private static boolean cosmicRenderCompat$useExtendedVertexFormat;
    @Unique private static boolean cosmicRenderCompat$separateEntityDraws;
    @Unique private static boolean cosmicRenderCompat$voxelizeLightBlocks;

    @Unique
    private static void cosmicRenderCompat$saveSettings() {
        WorldRenderingSettings settings = WorldRenderingSettings.INSTANCE;
        cosmicRenderCompat$blockStateIds = settings.getBlockStateIds();
        cosmicRenderCompat$blockTypeIds = settings.getBlockTypeIds();
        cosmicRenderCompat$entityIds = settings.getEntityIds();
        cosmicRenderCompat$itemIds = settings.getItemIds();
        cosmicRenderCompat$ambientOcclusionLevel = settings.getAmbientOcclusionLevel();
        cosmicRenderCompat$disableDirectionalShading = settings.shouldDisableDirectionalShading();
        cosmicRenderCompat$useSeparateAo = settings.shouldUseSeparateAo();
        cosmicRenderCompat$useExtendedVertexFormat = settings.shouldUseExtendedVertexFormat();
        cosmicRenderCompat$separateEntityDraws = settings.shouldSeparateEntityDraws();
        cosmicRenderCompat$voxelizeLightBlocks = settings.shouldVoxelizeLightBlocks();
        cosmicRenderCompat$saved = true;
    }

    // the chunk rebuild for the new level (LevelRenderer.setLevel) runs right after this, with these settings
    @Unique
    private static void cosmicRenderCompat$restoreSettings() {
        if (!cosmicRenderCompat$saved) return;
        WorldRenderingSettings settings = WorldRenderingSettings.INSTANCE;
        settings.setBlockStateIds(cosmicRenderCompat$blockStateIds);
        settings.setBlockTypeIds(cosmicRenderCompat$blockTypeIds);
        // setEntityIds does not accept null (it reads the map right away). It is null when no pack is in use
        // (shaders off): then nothing set it before the trip either, so there is nothing to put back.
        if (cosmicRenderCompat$entityIds != null) settings.setEntityIds(cosmicRenderCompat$entityIds);
        settings.setItemIds(cosmicRenderCompat$itemIds);
        settings.setAmbientOcclusionLevel(cosmicRenderCompat$ambientOcclusionLevel);
        settings.setDisableDirectionalShading(cosmicRenderCompat$disableDirectionalShading);
        settings.setUseSeparateAo(cosmicRenderCompat$useSeparateAo);
        settings.setUseExtendedVertexFormat(cosmicRenderCompat$useExtendedVertexFormat);
        settings.setSeparateEntityDraws(cosmicRenderCompat$separateEntityDraws);
        settings.setVoxelizeLightBlocks(cosmicRenderCompat$voxelizeLightBlocks);
        cosmicRenderCompat$saved = false;
    }

    private static boolean cosmicRenderCompat$isSpace(NamespacedId dimension) {
        return dimension != null && SpaceDimensions.isSpace(dimension.getNamespace(), dimension.getName());
    }
}
