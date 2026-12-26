package com.ludicrous.bootstrap;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class LudicrousBootstrapTest {
    @Test
    void evaluatesModuleStatesOnDedicatedServerAndWithYieldedMods(@TempDir Path tempDir) {
        Path cfgFile = tempDir.resolve("ludicrous.json");
        LudicrousBootstrap.initializeWith(true, Set.of("lithium"), cfgFile);

        assertEquals(
            ModuleRuntimeState.INACTIVE_WRONG_SIDE,
            LudicrousBootstrap.evaluateModuleState(OptimizationModule.LIGHTMAP_CACHING)
        );
        assertEquals(
            ModuleRuntimeState.YIELDED_TO_MOD,
            LudicrousBootstrap.evaluateModuleState(OptimizationModule.HOPPER_INVENTORY_CACHING)
        );
        assertEquals(
            ModuleRuntimeState.ACTIVE,
            LudicrousBootstrap.evaluateModuleState(OptimizationModule.BLOCKSTATE_TABLE_DEDUP)
        );
        assertEquals(
            ModuleRuntimeState.CONFIGURED_UPCOMING,
            LudicrousBootstrap.evaluateModuleState(OptimizationModule.ASYNC_CHUNK_REGION_IO)
        );

        String report = LudicrousBootstrap.buildDiagnosticsReport();
        assertTrue(report.contains("Ludicrous Diagnostics"));
        assertTrue(report.contains("Lithium"));
    }
}
