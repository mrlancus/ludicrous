package com.ludicrous.client.tick;

import com.ludicrous.bootstrap.HardwareDetector;
import com.ludicrous.bootstrap.HardwareProfile;
import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.config.LudicrousConfig;
import com.ludicrous.config.PerformancePreset;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class Milestone1ControllersTest {
    @Test
    void backgroundFpsControllerCapsUnfocusedAndMinimizedWindows() {
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.POTATO_MAC, PerformancePreset.POTATO_MAC);

        // Focused window keeps full vanilla FPS limit
        var focused = BackgroundFpsController.evaluate(120, true, false, cfg);
        assertEquals(120, focused.framerateLimit());
        assertEquals(LudicrousRuntimeMetrics.ThrottleState.NORMAL, focused.state());

        // Unfocused window caps to 15 FPS on Potato Mac
        var unfocused = BackgroundFpsController.evaluate(120, false, false, cfg);
        assertEquals(15, unfocused.framerateLimit());
        assertEquals(LudicrousRuntimeMetrics.ThrottleState.UNFOCUSED, unfocused.state());

        // Minimized window caps to 1 FPS on Potato Mac
        var minimized = BackgroundFpsController.evaluate(120, false, true, cfg);
        assertEquals(1, minimized.framerateLimit());
        assertEquals(LudicrousRuntimeMetrics.ThrottleState.MINIMIZED, minimized.state());

        // Never raises limit above vanilla cap
        var lowVanilla = BackgroundFpsController.evaluate(10, false, false, cfg);
        assertEquals(10, lowVanilla.framerateLimit());

        // Respects master switch OFF
        cfg.general.masterEnabled = false;
        var paused = BackgroundFpsController.evaluate(120, false, true, cfg);
        assertEquals(120, paused.framerateLimit());
        assertEquals(LudicrousRuntimeMetrics.ThrottleState.NORMAL, paused.state());
    }

    @Test
    void workerThreadGovernorBoundsIntelMacAndRespectsOverrides() {
        HardwareProfile intelMac = HardwareDetector.detect("Mac OS X", "x86_64", 8, 4096, false, Set.of());
        LudicrousConfig cfg = LudicrousConfig.createForPreset(PerformancePreset.AUTO, intelMac.recommendedPreset());

        // Caps vanilla's 7 threads down to 2 on an 8-thread Intel Mac
        assertEquals(2, WorkerThreadGovernor.computeCap(7, intelMac, cfg, null));

        // Explicit user slider override (4 threads)
        cfg.tick.workerThreadCap = 4;
        assertEquals(4, WorkerThreadGovernor.computeCap(7, intelMac, cfg, null));

        // Explicit JVM -Dmax.bg.threads property takes precedence
        assertEquals(7, WorkerThreadGovernor.computeCap(7, intelMac, cfg, "7"));

        // High-core 16-thread desktop (e.g. 9800X3D) gets a 12-thread worker budget (leaving 4 for render/server/driver)
        HardwareProfile desktop = HardwareDetector.detect("Windows 11", "amd64", 16, 8192, false, Set.of("iris"));
        LudicrousConfig desktopCfg = LudicrousConfig.createForPreset(PerformancePreset.DESKTOP, desktop.recommendedPreset());
        assertEquals(12, WorkerThreadGovernor.computeCap(15, desktop, desktopCfg, null));
    }
}
