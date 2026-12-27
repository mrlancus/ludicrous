package com.ludicrous.config;

import com.ludicrous.bootstrap.OptimizationModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LudicrousConfigTest {
    @Test
    void appliesPresetsAndDetectsManualCustomization() {
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.POTATO_MAC, PerformancePreset.POTATO_MAC);
        assertEquals(PerformancePreset.POTATO_MAC, cfg.general.preset);
        assertEquals(15, cfg.tick.unfocusedFpsLimit);
        assertEquals(1, cfg.tick.minimizedFpsLimit);
        assertEquals(LeafCullingMode.DEPTH_2, cfg.culling.leafCullingMode);
        assertTrue(cfg.matchesTemplate(PerformancePreset.POTATO_MAC, PerformancePreset.POTATO_MAC));

        cfg.culling.closeSafetyRadius = 12;
        cfg.syncPresetAfterManualEdit(PerformancePreset.POTATO_MAC);
        assertEquals(PerformancePreset.CUSTOM, cfg.general.preset);
    }

    @Test
    void ultraSafePresetDisablesVisualCullingOnly() {
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.ULTRA_SAFE, PerformancePreset.BALANCED);
        assertTrue(cfg.isModuleEnabled(OptimizationModule.LIGHTMAP_CACHING));
        assertTrue(cfg.isModuleEnabled(OptimizationModule.BLOCKSTATE_TABLE_DEDUP));
        assertFalse(cfg.isModuleEnabled(OptimizationModule.ASYNC_OCCLUSION_CULLING));
        assertFalse(cfg.isModuleEnabled(OptimizationModule.LEAF_FACE_CULLING));
    }

    @Test
    void masterSwitchDisablesAllModules() {
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.HYPIXEL, PerformancePreset.HYPIXEL);
        assertTrue(cfg.isModuleEnabled(OptimizationModule.HYPIXEL_HOLOGRAM_TEXT_CACHE));
        cfg.general.masterEnabled = false;
        for (OptimizationModule module : OptimizationModule.values()) {
            assertFalse(cfg.isModuleEnabled(module));
        }
    }

    @Test
    void roundTripsJsonAndClampsOutOfRangeValues(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("ludicrous.json");
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.HYPIXEL, PerformancePreset.BALANCED);
        cfg.tick.unfocusedFpsLimit = 999;
        cfg.tick.minimizedFpsLimit = -5;
        cfg.culling.closeSafetyRadius = 0;
        cfg.save(file);

        assertTrue(Files.exists(file));
        LudicrousConfig reloaded = LudicrousConfig.load(file, PerformancePreset.BALANCED);
        // Diverging from HYPIXEL's template promotes preset cleanly to CUSTOM instead of silently overwriting user values
        assertEquals(PerformancePreset.CUSTOM, reloaded.general.preset);
        assertEquals(QuickToggleKey.F9, reloaded.general.liveToggleKey);
        assertEquals(60, reloaded.tick.unfocusedFpsLimit);
        assertEquals(1, reloaded.tick.minimizedFpsLimit);
        assertEquals(2, reloaded.culling.closeSafetyRadius);
    }

    @Test
    void roundTripsUnmodifiedPresetCleanly(@TempDir Path tempDir) {
        Path file = tempDir.resolve("ludicrous_clean.json");
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.HYPIXEL, PerformancePreset.BALANCED);
        cfg.save(file);

        LudicrousConfig reloaded = LudicrousConfig.load(file, PerformancePreset.BALANCED);
        assertEquals(PerformancePreset.HYPIXEL, reloaded.general.preset);
        assertEquals(LudicrousConfig.CURRENT_SCHEMA_VERSION, reloaded.schemaVersion);
    }

    @Test
    void v1ToV2MigrationPreservesUltraSafeAndExistingManualEdits(@TempDir Path tempDir) throws Exception {
        // v1 ULTRA_SAFE must NOT have aggressive culling enabled by v2 migration
        Path ultraFile = tempDir.resolve("ultra_v1.json");
        Files.writeString(ultraFile, """
            {
              "schemaVersion": 1,
              "general": { "preset": "ULTRA_SAFE", "masterEnabled": true },
              "culling": { "asyncOcclusionCulling": false, "leafCullingMode": "OFF" }
            }
            """);
        LudicrousConfig migratedUltra = LudicrousConfig.load(ultraFile, PerformancePreset.POTATO_MAC);
        assertEquals(LudicrousConfig.CURRENT_SCHEMA_VERSION, migratedUltra.schemaVersion);
        assertEquals(PerformancePreset.ULTRA_SAFE, migratedUltra.general.preset);
        assertFalse(migratedUltra.culling.asyncOcclusionCulling);
        assertFalse(migratedUltra.culling.frustumCullBlockEntities);
        assertFalse(migratedUltra.render.entityShadowFastPath);
        assertFalse(migratedUltra.tick.environmentBiomeCache);
        assertTrue(migratedUltra.render.guiTextAndFontCache);

        // v1 manual edit must NOT be overwritten when migrating v2 fields
        Path customFile = tempDir.resolve("custom_v1.json");
        Files.writeString(customFile, """
            {
              "schemaVersion": 1,
              "general": { "preset": "AUTO", "masterEnabled": true },
              "culling": { "closeSafetyRadius": 13, "occlusionTraceDistance": 96 }
            }
            """);
        LudicrousConfig migratedCustom = LudicrousConfig.load(customFile, PerformancePreset.POTATO_MAC);
        assertEquals(LudicrousConfig.CURRENT_SCHEMA_VERSION, migratedCustom.schemaVersion);
        assertEquals(13, migratedCustom.culling.closeSafetyRadius);
        assertEquals(96, migratedCustom.culling.occlusionTraceDistance);
    }

    @Test
    void recoversCleanlyFromCorruptJson(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("ludicrous.json");
        Files.writeString(file, "{ not valid json !!!");

        LudicrousConfig recovered = LudicrousConfig.load(file, PerformancePreset.POTATO_MAC);
        assertEquals(PerformancePreset.AUTO, recovered.general.preset);
        assertEquals(PerformancePreset.POTATO_MAC, recovered.effectivePreset(PerformancePreset.POTATO_MAC));
    }

    @Test
    void deepCopyIsIndependent() {
        LudicrousConfig original = LudicrousConfig.createForPreset(PerformancePreset.BALANCED, PerformancePreset.BALANCED);
        LudicrousConfig copy = original.copy();
        copy.culling.occlusionTraceDistance = 200;
        copy.general.masterEnabled = false;

        assertEquals(128, original.culling.occlusionTraceDistance);
        assertTrue(original.general.masterEnabled);
    }
}
