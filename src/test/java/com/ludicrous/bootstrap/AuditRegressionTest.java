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
    void unimplementedIrisModulesNeverReportAsActive() {
        // Audit H7: phantom Iris modules must report isImplemented() == false until implemented
        assertFalse(OptimizationModule.IRIS_SHADOW_PASS_CULLING.isImplemented());
        assertFalse(OptimizationModule.IRIS_REVERSED_Z_SHADOW_FIX.isImplemented());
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
}
