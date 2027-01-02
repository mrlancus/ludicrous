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
 * 3. Startup-only module gating while letting runtime-toggleable mixins respond live to F9 & Mod Menu.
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

        Optional<OptimizationModule> moduleOpt = OptimizationModule.findByMixinClassName(mixinClassName);
        if (moduleOpt.isEmpty()) {
            return true;
        }

        OptimizationModule module = moduleOpt.get();
        if (LudicrousBootstrap.config().general.autoCompatYielding
            && mixinClassName.endsWith(".FastBiomeLookupMixin")
            && LudicrousBootstrap.compatReport().yieldedTo(OptimizationModule.FAST_VOXEL_SHAPE_MATH).contains("Lithium")) {
            LudicrousConstants.LOGGER.info(
                "Skipping mixin {} — Auto-yielded to Lithium biome access optimization",
                mixinClassName
            );
            return false;
        }
        if (LudicrousBootstrap.config().general.autoCompatYielding
            && mixinClassName.endsWith(".ModelPartCubeFastCompileMixin")
            && LudicrousBootstrap.compatReport().isEntityModelRenderModLoaded()) {
            LudicrousConstants.LOGGER.info(
                "Skipping mixin {} — Auto-yielded to Sodium/Iris/EMF entity model cube pipeline",
                mixinClassName
            );
            return false;
        }
        if (LudicrousBootstrap.config().general.autoCompatYielding
            && LudicrousBootstrap.compatReport().isYielded(module)) {
            LudicrousConstants.LOGGER.info(
                "Skipping mixin {} ({}) — {}",
                mixinClassName,
                module.displayName(),
                LudicrousBootstrap.compatReport().yieldReason(module)
            );
            return false;
        }

        // Soft-dependency gate: Iris shadow, reversed-Z, and Photon GLSL mixins ONLY load when Iris is installed
        if (mixinClassName.startsWith("com.ludicrous.mixin.client.render.iris.")) {
            if (!LudicrousBootstrap.compatReport().isIrisLoaded()) {
                return false;
            }
            if (targetClassName != null
                && targetClassName.startsWith("net.irisshaders.iris.")
                && !isTargetClassPresent(targetClassName)) {
                LudicrousConstants.LOGGER.info(
                    "Skipping optional Iris mixin {} — target class {} not found in installed Iris build",
                    mixinClassName,
                    targetClassName
                );
                return false;
            }
        }

        // Runtime-toggleable mixins load unconditionally (unless yielded) so in-game Mod Menu
        // toggles, presets, and F9 live A/B switching work immediately without restarting.
        if (!module.requiresRestart()) {
            return true;
        }

        if (!LudicrousBootstrap.config().general.masterEnabled) {
            return false;
        }
        ModuleRuntimeState state = LudicrousBootstrap.evaluateModuleState(module);
        return state == ModuleRuntimeState.ACTIVE || state == ModuleRuntimeState.CONFIGURED_UPCOMING;
    }

    private static boolean isTargetClassPresent(String binaryClassName) {
        String resourcePath = binaryClassName.replace('.', '/') + ".class";
        ClassLoader loader = LudicrousMixinPlugin.class.getClassLoader();
        return loader != null && loader.getResource(resourcePath) != null;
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
