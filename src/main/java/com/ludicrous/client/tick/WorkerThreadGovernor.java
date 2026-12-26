package com.ludicrous.client.tick;

import com.ludicrous.bootstrap.HardwareProfile;
import com.ludicrous.config.LudicrousConfig;

/**
 * Pure policy calculating a laptop-safe background worker thread cap for Minecraft's
 * {@code Util.maxAllowedExecutorThreads()}, preventing thermal throttling and render-thread
 * contention on Intel Macs and low-core CPUs.
 */
public final class WorkerThreadGovernor {
    private static final String JVM_OVERRIDE_PROPERTY = "max.bg.threads";

    private WorkerThreadGovernor() {
    }

    public static int computeCap(
        int vanillaThreads,
        HardwareProfile hardwareProfile,
        LudicrousConfig config,
        String jvmOverridePropertyValue
    ) {
        if (vanillaThreads <= 1) {
            return Math.max(1, vanillaThreads);
        }
        // Respect explicit JVM launch flag (-Dmax.bg.threads=N) if the user provided one
        if (jvmOverridePropertyValue != null && !jvmOverridePropertyValue.isBlank()) {
            return vanillaThreads;
        }
        if (config == null || !config.general.masterEnabled || !config.tick.workerThreadGovernor) {
            return vanillaThreads;
        }

        int targetCap = config.tick.workerThreadCap > 0
            ? config.tick.workerThreadCap
            : hardwareProfile.recommendedWorkerThreads();

        return Math.max(1, Math.min(vanillaThreads, targetCap));
    }

    public static int computeCurrentCap(int vanillaThreads, HardwareProfile hardwareProfile, LudicrousConfig config) {
        return computeCap(vanillaThreads, hardwareProfile, config, System.getProperty(JVM_OVERRIDE_PROPERTY));
    }
}
