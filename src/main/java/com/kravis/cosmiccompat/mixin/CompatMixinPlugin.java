package com.kravis.cosmiccompat.mixin;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Applies a mixin only when every mod it touches is installed, so a missing optional mod
 * (Oculus, Embeddium, Voxy) never becomes a failed mixin target. Rule: the sub-package
 * names the mods needed — oculus.* needs Oculus, voxy.* needs Voxy, soulshade.* needs Soul Shade, and a
 * soulshade mixin whose name contains "Oculus" or "ShaderRewrite" needs both, and a voxy
 * mixin whose name contains "Bloom" also needs Soul Shade.
 */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private static final String SOUL_SHADE = "shade";
    private static final String OCULUS = "oculus";
    private static final String VOXY = "voxy";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        if (mixinClassName.contains(".mixin.oculus.")) {
            return isLoaded(OCULUS);
        }
        if (mixinClassName.contains(".mixin.voxy.")) {
            return isLoaded(VOXY) && (!name.contains("Bloom") || isLoaded(SOUL_SHADE));
        }
        if (mixinClassName.contains(".mixin.soulshade.")) {
            boolean needsOculus = name.contains("Oculus") || name.contains("ShaderRewrite");
            return isLoaded(SOUL_SHADE) && (!needsOculus || isLoaded(OCULUS));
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
