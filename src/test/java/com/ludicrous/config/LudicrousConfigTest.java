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
        assertEquals(PerformancePreset.HYPIXEL, reloaded.general.preset);
        assertEquals(QuickToggleKey.F9, reloaded.general.liveToggleKey);
        assertEquals(60, reloaded.tick.unfocusedFpsLimit);
        assertEquals(1, reloaded.tick.minimizedFpsLimit);
        assertEquals(2, reloaded.culling.closeSafetyRadius);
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
