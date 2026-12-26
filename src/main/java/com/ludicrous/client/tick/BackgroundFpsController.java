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

    public static Decision evaluate(
        int vanillaLimit,
        boolean focused,
        boolean minimizedOrIconified,
        LudicrousConfig config
    ) {
        if (config == null || !config.general.masterEnabled || !config.tick.backgroundFpsThrottling) {
            return new Decision(vanillaLimit, LudicrousRuntimeMetrics.ThrottleState.NORMAL);
        }

        if (minimizedOrIconified) {
            int capped = Math.max(1, Math.min(vanillaLimit, config.tick.minimizedFpsLimit));
            return new Decision(capped, LudicrousRuntimeMetrics.ThrottleState.MINIMIZED);
        }

        if (!focused) {
            int capped = Math.max(1, Math.min(vanillaLimit, config.tick.unfocusedFpsLimit));
            return new Decision(capped, LudicrousRuntimeMetrics.ThrottleState.UNFOCUSED);
        }

        return new Decision(vanillaLimit, LudicrousRuntimeMetrics.ThrottleState.NORMAL);
    }
}
