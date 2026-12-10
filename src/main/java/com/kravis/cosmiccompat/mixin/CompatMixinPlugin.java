package com.kravis.cosmiccompat.mixin;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Applies a mixin only when every mod it touches is installed, so a missing optional mod
 * (Oculus, Voxy, Soul Shade) never becomes a failed mixin target.
 * <p>
 * Rule: every folder between {@code mixin} and the class names one mod the mixin needs. So
 * {@code mixin.voxy.X} needs Voxy, {@code mixin.soulshade.oculus.X} needs Soul Shade and Oculus, and
 * {@code mixin.X} needs nothing optional. A folder name that is not in {@link #FOLDER_TO_MOD} stops the mixin
 * from loading (with a log line), so a typo can never load a mixin without its mod.
 */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private static final Logger LOGGER = LoggerFactory.getLogger("Cosmic Render Compat");
    private static final String ROOT = ".mixin.";
    private static final Map<String, String> FOLDER_TO_MOD = Map.of(
            "oculus", "oculus",
            "voxy", "voxy",
            "soulshade", "shade");

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        int root = mixinClassName.indexOf(ROOT);
        int lastDot = mixinClassName.lastIndexOf('.');
        if (root < 0 || lastDot <= root + ROOT.length() - 1) return true;
        for (String folder : mixinClassName.substring(root + ROOT.length(), lastDot).split("\\.")) {
            String modId = FOLDER_TO_MOD.get(folder);
            if (modId == null) {
                LOGGER.error("Unknown mixin folder '{}', not applying {}", folder, mixinClassName);
                return false;
            }
            if (!isLoaded(modId)) return false;
        }
        return true;
    }

    private static boolean isLoaded(String modId) {
        LoadingModList mods = FMLLoader.getLoadingModList();
        return mods != null && mods.getModFileById(modId) != null;
    }

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
