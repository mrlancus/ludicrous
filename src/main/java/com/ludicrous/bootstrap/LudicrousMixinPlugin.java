package com.ludicrous.bootstrap;

import com.ludicrous.LudicrousConstants;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Early-bootstrap Mixin config plugin that enforces:
 * 1. Strict client vs. server side boundaries.
 * 2. Auto-yielding when overlapping performance mods are installed.
 * 3. Per-module user configuration toggles and master kill switch.
 */
public final class LudicrousMixinPlugin implements IMixinConfigPlugin {
    @Override
    public void onLoad(String mixinPackage) {
        LudicrousBootstrap.ensureInitialized();
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        LudicrousBootstrap.ensureInitialized();

        // Hard safety gate: never apply client mixins on a dedicated server
        if (LudicrousBootstrap.hardwareProfile().isDedicatedServer()
            && mixinClassName.startsWith("com.ludicrous.mixin.client.")) {
            return false;
        }

        if (!LudicrousBootstrap.config().general.masterEnabled) {
            return false;
        }

        Optional<OptimizationModule> moduleOpt = OptimizationModule.findByMixinClassName(mixinClassName);
        if (moduleOpt.isEmpty()) {
            return true;
        }

        OptimizationModule module = moduleOpt.get();
        ModuleRuntimeState state = LudicrousBootstrap.evaluateModuleState(module);
        if (state == ModuleRuntimeState.YIELDED_TO_MOD) {
            LudicrousConstants.LOGGER.info(
                "Skipping mixin {} ({}) — {}",
                mixinClassName,
                module.displayName(),
                LudicrousBootstrap.compatReport().yieldReason(module)
            );
            return false;
        }
        return state == ModuleRuntimeState.ACTIVE || state == ModuleRuntimeState.CONFIGURED_UPCOMING;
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
