package com.ludicrous.bootstrap;

import com.ludicrous.client.culling.VoxelDdaRaytracer;
import com.ludicrous.client.hypixel.HologramTextCache;
import com.ludicrous.client.tick.BackgroundFpsController;
import com.ludicrous.config.LudicrousConfig;
import com.ludicrous.config.PerformancePreset;
import com.ludicrous.server.tick.PoiLookupCache;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Regression suite covering every critical, high, and medium bug discovered in the full codebase audit.
 */
class AuditRegressionTest {
    @Test
    void implementedIrisAndPhotonModulesReportAsActiveInMilestone7() {
        assertTrue(OptimizationModule.IRIS_SHADOW_PASS_CULLING.isImplemented());
        assertTrue(OptimizationModule.IRIS_REVERSED_Z_SHADOW_FIX.isImplemented());
        assertTrue(OptimizationModule.PHOTON_SHADER_OPTIMIZER.isImplemented());
        assertTrue(OptimizationModule.GUI_TEXT_AND_FONT_CACHE.isImplemented());
        assertTrue(OptimizationModule.FAST_LIGHT_ENGINE.isImplemented());
        assertTrue(OptimizationModule.FAST_WORLDGEN_NOISE.isImplemented());
        assertTrue(OptimizationModule.BLOCK_ENTITY_FRUSTUM_CULLING.isImplemented());
    }

    @Test
    void hologramCacheDetectsLegacyObfuscatedSectionK() {
        // Audit M5: legacy literal §k / §K sequences must bypass cache
        assertTrue(HologramTextCache.containsObfuscatedStyle(Component.literal("§k12345")));
        assertTrue(HologramTextCache.containsObfuscatedStyle(Component.literal("Boss §K???")));
        assertFalse(HologramTextCache.containsObfuscatedStyle(Component.literal("§aLevel 100 §6Jerry")));
    }

    @Test
    void manualJsonEditsUnderAutoPresetArePreservedOnLoad(@TempDir Path tempDir) {
        // Audit L11: manual edits made in ludicrous.json while preset == AUTO must not be overwritten
        Path cfgPath = tempDir.resolve("ludicrous.json");
        LudicrousConfig initial = LudicrousConfig.createForPreset(PerformancePreset.AUTO, PerformancePreset.POTATO_MAC);
        initial.culling.closeSafetyRadius = 11;
        initial.save(cfgPath);

        LudicrousConfig reloaded = LudicrousConfig.load(cfgPath, PerformancePreset.POTATO_MAC);
        assertEquals(11, reloaded.culling.closeSafetyRadius);
        assertEquals(PerformancePreset.CUSTOM, reloaded.general.preset);
    }

    @Test
    void closestPointBoxDistanceProtectsLargeMobsNearCamera() {
        // Audit M2: a 6x6x6 mob whose center is 7 blocks away has closest face 4 blocks away (<= safety 6)
        double distSq = VoxelDdaRaytracer.distanceSqToBox(0.0, 0.0, 0.0, 4.0, -3.0, -3.0, 10.0, 3.0, 3.0);
        assertEquals(16.0, distSq, 1e-9);
    }

    @Test
    void zeroAllocBackgroundFpsMatchesEvaluateDecision() {
        // Audit L3
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.POTATO_MAC, PerformancePreset.POTATO_MAC);
        assertEquals(15, BackgroundFpsController.evaluateLimit(120, false, false, cfg));
        assertEquals(1, BackgroundFpsController.evaluateLimit(120, false, true, cfg));
        assertEquals(120, BackgroundFpsController.evaluateLimit(120, true, false, cfg));
        assertEquals(LudicrousRuntimeMetrics.ThrottleState.MINIMIZED,
            BackgroundFpsController.evaluateState(false, true, cfg));
    }

    @Test
    void poiLookupCacheZeroBoxingByteLookupAndInvalidationWorks() {
        // Audit L5
        PoiLookupCache cache = new PoiLookupCache(256);
        ResourceKey<PoiType> key = ResourceKey.create(Registries.POINT_OF_INTEREST_TYPE, Identifier.parse("minecraft:home"));
        assertEquals(PoiLookupCache.MISS, cache.getByte(key, 42L));
        cache.put(key, 42L, true);
        assertEquals(PoiLookupCache.TRUE, cache.getByte(key, 42L));
        cache.put(key, 99L, false);
        assertEquals(PoiLookupCache.FALSE, cache.getByte(key, 99L));
        cache.invalidateAll();
        assertEquals(PoiLookupCache.MISS, cache.getByte(key, 42L));
        assertEquals(0, cache.size());
    }

    @Test
    void compatMatrixYieldsNewM6ModulesToScalableLuxKryptonAndNoiseium() {
        CompatMatrix.CompatReport report = CompatMatrix.evaluate(Set.of("scalablelux", "krypton", "noiseium", "create"));
        assertTrue(report.isYielded(OptimizationModule.FAST_LIGHT_ENGINE));
        assertTrue(report.isYielded(OptimizationModule.FAST_NETWORK_VARINT));
        assertTrue(report.isYielded(OptimizationModule.FAST_WORLDGEN_NOISE));
        assertTrue(report.isCreateOrFlywheelLoaded());
    }

    @Test
    void fontReloadEpochIncrementsMonotonically() {
        // Audit C3
        int before = LudicrousBootstrap.fontReloadEpoch();
        int after = LudicrousBootstrap.bumpFontReloadEpoch();
        assertEquals(before + 1, after);
        assertEquals(after, LudicrousBootstrap.fontReloadEpoch());
    }

    @Test
    void noNestedOrInnerClassesExistInsideMixinPackage() throws Exception {
        // SpongeMixin forbids classloading any auxiliary/nested class from inside the mixin package at runtime.
        java.net.URL location = LudicrousBootstrap.class.getProtectionDomain().getCodeSource().getLocation();
        java.nio.file.Path classesRoot = java.nio.file.Path.of(location.toURI());
        java.nio.file.Path mixinRoot = classesRoot.resolve("com/ludicrous/mixin");
        if (java.nio.file.Files.isDirectory(mixinRoot)) {
            java.util.List<String> illegalInnerClasses;
            try (var stream = java.nio.file.Files.walk(mixinRoot)) {
                illegalInnerClasses = stream
                    .filter(p -> p.getFileName().toString().endsWith(".class") && p.getFileName().toString().contains("$"))
                    .map(p -> classesRoot.relativize(p).toString())
                    .toList();
            }
            assertTrue(
                illegalInnerClasses.isEmpty(),
                "Found illegal nested/inner classes inside com.ludicrous.mixin.*: " + illegalInnerClasses
            );
        }
    }

    @Test
    void styleHasherDistinguishesCustomFontsAndFlagsUncacheableStyles() {
        net.minecraft.network.chat.Style defaultStyle = net.minecraft.network.chat.Style.EMPTY.withColor(0xFFFFFF);
        net.minecraft.network.chat.Style customFontStyle = defaultStyle.withFont(
            new net.minecraft.network.chat.FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", "alt"))
        );
        // Vanilla Style#hashCode() omits font; StyleHasher MUST distinguish them!
        assertNotEquals(
            com.ludicrous.client.render.StyleHasher.visualHash(defaultStyle),
            com.ludicrous.client.render.StyleHasher.visualHash(customFontStyle)
        );
        assertTrue(com.ludicrous.client.render.StyleHasher.isDynamicOrUncacheable(
            net.minecraft.network.chat.Style.EMPTY.withObfuscated(true)
        ));
        assertFalse(com.ludicrous.client.render.StyleHasher.isDynamicOrUncacheable(defaultStyle));
    }

    @Test
    void hologramCacheRejectsKeybindContents() {
        assertTrue(HologramTextCache.isUncacheable(Component.keybind("key.jump")));
        assertFalse(HologramTextCache.isUncacheable(Component.literal("Static Skyblock NPC")));
    }

    @Test
    void dataLayerStorageMap3dHashIsCollisionFreeAcross4x4x4Cube() {
        boolean[] seen = new boolean[64];
        for (int x = 0; x < 4; x++) {
            for (int y = 0; y < 4; y++) {
                for (int z = 0; z < 4; z++) {
                    long k = net.minecraft.core.SectionPos.asLong(x + 12, y - 4, z + 28);
                    int slot = ((int) (k & 3L))
                        | (((int) ((k >>> 20) & 3L)) << 2)
                        | (((int) ((k >>> 42) & 3L)) << 4);
                    assertFalse(seen[slot], "Collision at 3D slot " + slot + " for (" + x + "," + y + "," + z + ")");
                    seen[slot] = true;
                }
            }
        }
    }

    @Test
    void compatMatrixYieldsModernFixMoonriseAndLithiumAllocCuts() {
        CompatMatrix.CompatReport report = CompatMatrix.evaluate(Set.of("lithium", "modernfix", "moonrise"));
        assertTrue(report.isYielded(OptimizationModule.HOT_PATH_ALLOCATION_CUTS));
        assertTrue(report.isYielded(OptimizationModule.BLOCKSTATE_TABLE_DEDUP));
        assertTrue(report.isYielded(OptimizationModule.FAST_LIGHT_ENGINE));
        assertTrue(report.isYielded(OptimizationModule.FAST_VOXEL_SHAPE_MATH));
        assertTrue(report.isYielded(OptimizationModule.CHUNK_SLICE_COLLISION_BROADPHASE));

        CompatMatrix.CompatReport moonriseOnly = CompatMatrix.evaluate(Set.of("moonrise"));
        assertTrue(moonriseOnly.isYielded(OptimizationModule.CHUNK_SLICE_COLLISION_BROADPHASE));
    }

    @Test
    void compatMatrixDetectsSodiumIrisAndEmfForModelCubeYielding() {
        assertFalse(CompatMatrix.evaluate(Set.of()).isEntityModelRenderModLoaded());
        assertTrue(CompatMatrix.evaluate(Set.of("sodium")).isEntityModelRenderModLoaded());
        assertTrue(CompatMatrix.evaluate(Set.of("iris")).isEntityModelRenderModLoaded());
        assertTrue(CompatMatrix.evaluate(Set.of("entity_model_features")).isEntityModelRenderModLoaded());
    }

    @Test
    void deferredNetSlowerModulesReportUnimplemented() {
        assertFalse(OptimizationModule.COMPACT_TRIG_LOOKUP.isImplemented());
        assertFalse(OptimizationModule.HOPPER_INVENTORY_CACHING.isImplemented());
        assertFalse(OptimizationModule.RANDOM_TICK_SECTION_BITMASKS.isImplemented());
        assertFalse(OptimizationModule.POI_LOOKUP_CACHE.isImplemented());
        assertTrue(OptimizationModule.FAST_NETWORK_VARINT.requiresRestart());
    }

    @Test
    void ephemeralLivePauseDoesNotMutatePersistedMasterEnabled(@TempDir Path tempDir) {
        LudicrousBootstrap.initializeWith(false, Set.of(), tempDir.resolve("ludicrous.json"));
        assertTrue(LudicrousBootstrap.isMasterEnabled());
        assertTrue(LudicrousBootstrap.config().general.masterEnabled);

        boolean nowEnabled = LudicrousBootstrap.toggleLivePause();
        assertFalse(nowEnabled);
        assertFalse(LudicrousBootstrap.isMasterEnabled());
        assertFalse(LudicrousBootstrap.fastLightActive);
        assertFalse(LudicrousBootstrap.guiTextCacheActive);
        assertFalse(LudicrousBootstrap.immediateBatchingActive);
        assertFalse(LudicrousBootstrap.hotPathAllocCutsActive);
        // Disk config flag MUST stay true so restarting Minecraft does not leave Ludicrous disabled!
        assertTrue(LudicrousBootstrap.config().general.masterEnabled);

        boolean resumed = LudicrousBootstrap.toggleLivePause();
        assertTrue(resumed);
        assertTrue(LudicrousBootstrap.isMasterEnabled());
    }

    @Test
    void distinctEqualNarrowBoxesMatchVanillaIntersectionParity() {
        double eps = 1.0E-9;
        assertTrue(com.ludicrous.common.math.FastVoxelShapeMath.boxesIntersect(
            0.5, 0.5, 0.5, 0.5 + eps, 0.5 + eps, 0.5 + eps,
            0.5, 0.5, 0.5, 0.5 + eps, 0.5 + eps, 0.5 + eps
        ));
    }

    @Test
    void hologramCacheDetectsNestedUncacheableTranslatableArgs() {
        Component nestedKeybind = Component.translatable("chat.type.text", Component.keybind("key.jump"));
        Component nestedObf = Component.translatable("chat.type.text", Component.literal("§ksecret"));
        Component staticTrans = Component.translatable("chat.type.text", Component.literal("Player"));
        assertTrue(HologramTextCache.isUncacheable(nestedKeybind));
        assertTrue(HologramTextCache.isUncacheable(nestedObf));
        assertFalse(HologramTextCache.isUncacheable(staticTrans));
    }

    @Test
    void styleHasherDistinguishesNullShadowFromExplicitZeroShadow() {
        net.minecraft.network.chat.Style defaultShadow = net.minecraft.network.chat.Style.EMPTY.withColor(0xFFFFFF);
        net.minecraft.network.chat.Style zeroShadow = defaultShadow.withShadowColor(0);
        assertNotEquals(
            com.ludicrous.client.render.StyleHasher.visualHash(defaultShadow),
            com.ludicrous.client.render.StyleHasher.visualHash(zeroShadow)
        );
    }

    @Test
    void diagnosticsReportReflectsLiveF9PauseState(@TempDir Path tempDir) {
        LudicrousBootstrap.initializeWith(false, Set.of(), tempDir.resolve("ludicrous.json"));
        LudicrousBootstrap.toggleLivePause();
        try {
            String report = LudicrousBootstrap.buildDiagnosticsReport();
            assertTrue(report.contains("PAUSED (Live F9)"), "Diagnostics must show live F9 pause: " + report);
        } finally {
            LudicrousBootstrap.toggleLivePause();
        }
    }

    @Test
    void irisMixinsDoNotApplyWhenIrisIsNotLoaded(@TempDir Path tempDir) {
        LudicrousBootstrap.initializeWith(false, Set.of("sodium", "skyblocker"), tempDir.resolve("skyblock.json"));
        LudicrousMixinPlugin plugin = new LudicrousMixinPlugin();
        assertFalse(plugin.shouldApplyMixin(
            "net.minecraft.client.renderer.entity.EntityRenderDispatcher",
            "com.ludicrous.mixin.client.render.iris.shadow.IrisShadowEntityCullingMixin"
        ));
        assertFalse(plugin.shouldApplyMixin(
            "net.irisshaders.iris.uniforms.CapturedRenderingState",
            "com.ludicrous.mixin.client.render.iris.reversedz.IrisReversedZShadowFixMixin"
        ));
        assertFalse(plugin.shouldApplyMixin(
            "net.irisshaders.iris.shaderpack.preprocessor.JcppProcessor",
            "com.ludicrous.mixin.client.render.iris.photon.IrisPhotonPreprocessorMixin"
        ));
    }
}
