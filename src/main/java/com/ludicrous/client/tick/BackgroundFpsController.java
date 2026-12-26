package com.ludicrous.client.tick;

import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.config.LudicrousConfig;

/**
 * Pure, API-agnostic framerate throttling policy for unfocused and minimized game windows.
 * Prevents Intel MacBooks and laptops from overheating when tabbed out without altering tick rate or packets.
 */
public final class BackgroundFpsController {
    public record Decision(int framerateLimit, LudicrousRuntimeMetrics.ThrottleState state) {
    }

    private BackgroundFpsController() {
    }

    /**
     * Zero-allocation framerate cap evaluation for the per-frame render loop (Audit L3).
     */
    public static int evaluateLimit(
        int vanillaLimit,
        boolean focused,
        boolean minimizedOrIconified,
        LudicrousConfig config
    ) {
        if (config == null || !config.general.masterEnabled || !config.tick.backgroundFpsThrottling) {
            return vanillaLimit;
        }
        if (minimizedOrIconified) {
            return Math.max(1, Math.min(vanillaLimit, config.tick.minimizedFpsLimit));
        }
        if (!focused) {
            return Math.max(1, Math.min(vanillaLimit, config.tick.unfocusedFpsLimit));
        }
        return vanillaLimit;
    }

    /**
     * Zero-allocation throttle state classification for telemetry.
     */
    public static LudicrousRuntimeMetrics.ThrottleState evaluateState(
        boolean focused,
        boolean minimizedOrIconified,
        LudicrousConfig config
    ) {
        if (config == null || !config.general.masterEnabled || !config.tick.backgroundFpsThrottling) {
            return LudicrousRuntimeMetrics.ThrottleState.NORMAL;
        }
        if (minimizedOrIconified) {
            return LudicrousRuntimeMetrics.ThrottleState.MINIMIZED;
        }
        if (!focused) {
            return LudicrousRuntimeMetrics.ThrottleState.UNFOCUSED;
        }
        return LudicrousRuntimeMetrics.ThrottleState.NORMAL;
    }

    public static Decision evaluate(
        int vanillaLimit,
        boolean focused,
        boolean minimizedOrIconified,
        LudicrousConfig config
    ) {
        return new Decision(
            evaluateLimit(vanillaLimit, focused, minimizedOrIconified, config),
            evaluateState(focused, minimizedOrIconified, config)
        );
    }
}
