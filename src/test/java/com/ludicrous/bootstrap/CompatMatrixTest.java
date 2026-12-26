package com.ludicrous.bootstrap;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CompatMatrixTest {
    @Test
    void detectsSodiumIrisAndModMenuAsCompanionsWithoutYielding() {
        CompatMatrix.CompatReport report = CompatMatrix.evaluate(Set.of("sodium", "iris", "modmenu", "spark"));
        assertEquals(4, report.detectedCompanions().size());
        assertTrue(report.yieldedModules().isEmpty());
    }

    @Test
    void yieldsOverlappingModulesToInstalledOptimizationMods() {
        CompatMatrix.CompatReport report = CompatMatrix.evaluate(Set.of(
            "lithium", "ferritecore", "entityculling", "moreculling",
            "immediatelyfast", "badoptimizations", "dynamic_fps", "c2me"
        ));

        assertTrue(report.isYielded(OptimizationModule.HOPPER_INVENTORY_CACHING));
        assertTrue(report.isYielded(OptimizationModule.FAST_VOXEL_SHAPE_MATH));
        assertTrue(report.isYielded(OptimizationModule.BLOCKSTATE_TABLE_DEDUP));
        assertTrue(report.isYielded(OptimizationModule.ASYNC_OCCLUSION_CULLING));
        assertTrue(report.isYielded(OptimizationModule.LEAF_FACE_CULLING));
        assertTrue(report.isYielded(OptimizationModule.IMMEDIATE_MODE_BATCHING));
        assertTrue(report.isYielded(OptimizationModule.LIGHTMAP_CACHING));
        assertTrue(report.isYielded(OptimizationModule.BACKGROUND_FPS_THROTTLER));
        assertTrue(report.isYielded(OptimizationModule.ASYNC_CHUNK_REGION_IO));

        // Non-overlapping Hypixel modules remain owned by Ludicrous
        assertFalse(report.isYielded(OptimizationModule.HYPIXEL_ARMOR_STAND_FAST_PATH));
        assertFalse(report.isYielded(OptimizationModule.HYPIXEL_HOLOGRAM_TEXT_CACHE));
        assertTrue(report.yieldReason(OptimizationModule.BLOCKSTATE_TABLE_DEDUP).contains("FerriteCore"));
    }
}
