package com.github.quiltservertools.ledger.platform;

import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

public class LedgerMixinPlugin implements IMixinConfigPlugin {
    private static final boolean DEDICATED_SERVER = FMLLoader.getDist().isDedicatedServer();
    private static final String COMPAT_PACKAGE = ".mixin.compat.";
    private static final Map<String, String> COMPAT_MODS = Map.of(
            "carryon", "carryon",
            "create", "create",
            "portablemobs", "portablemobs"
    );

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return DEDICATED_SERVER && isCompatModPresent(mixinClassName);
    }

    private static boolean isCompatModPresent(String mixinClassName) {
        int index = mixinClassName.indexOf(COMPAT_PACKAGE);
        if (index < 0) {
            return true;
        }
        String rest = mixinClassName.substring(index + COMPAT_PACKAGE.length());
        String modId = COMPAT_MODS.get(rest.substring(0, Math.max(rest.indexOf('.'), 0)));
        return modId == null || LoadingModList.get().getModFileById(modId) != null;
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
