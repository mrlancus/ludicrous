package com.ludicrous.bootstrap;

import com.ludicrous.config.PerformancePreset;

import java.util.Locale;

/**
 * Snapshot of detected host hardware, JVM memory ceiling, and active graphics backend.
 * Populated safely without touching OpenGL or client-only classes.
 */
public final class HardwareProfile {
    public enum OsFamily {
        MACOS("macOS"),
        WINDOWS("Windows"),
        LINUX("Linux"),
        OTHER("Other");

        private final String label;

        OsFamily(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final OsFamily osFamily;
    private final String osName;
    private final String osArch;
    private final int cpuCores;
    private final long maxHeapMb;
    private final boolean dedicatedServer;
    private final PerformancePreset recommendedPreset;
    private final String recommendationReason;

    private volatile String graphicsBackend = "Detecting (Blaze3D)...";
    private volatile String gpuName = "Unknown";

    public HardwareProfile(
        OsFamily osFamily,
        String osName,
        String osArch,
        int cpuCores,
        long maxHeapMb,
        boolean dedicatedServer,
        PerformancePreset recommendedPreset,
        String recommendationReason
    ) {
        this.osFamily = osFamily == null ? OsFamily.OTHER : osFamily;
        this.osName = osName == null ? "unknown" : osName;
        this.osArch = osArch == null ? "unknown" : osArch;
        this.cpuCores = Math.max(1, cpuCores);
        this.maxHeapMb = Math.max(256, maxHeapMb);
        this.dedicatedServer = dedicatedServer;
        this.recommendedPreset = recommendedPreset == null ? PerformancePreset.BALANCED : recommendedPreset;
        this.recommendationReason = recommendationReason == null ? "" : recommendationReason;
        if (dedicatedServer) {
            this.graphicsBackend = "Headless (Dedicated Server)";
            this.gpuName = "N/A";
        }
    }

    public OsFamily osFamily() {
        return osFamily;
    }

    public String osName() {
        return osName;
    }

    public String osArch() {
        return osArch;
    }

    public int cpuCores() {
        return cpuCores;
    }

    public long maxHeapMb() {
        return maxHeapMb;
    }

    public boolean isDedicatedServer() {
        return dedicatedServer;
    }

    public boolean isIntelMac() {
        if (osFamily != OsFamily.MACOS) {
            return false;
        }
        String arch = osArch.toLowerCase(Locale.ROOT);
        return arch.contains("x86_64") || arch.contains("amd64") || arch.equals("x86");
    }

    public boolean isAppleSiliconMac() {
        if (osFamily != OsFamily.MACOS) {
            return false;
        }
        String arch = osArch.toLowerCase(Locale.ROOT);
        return arch.contains("aarch64") || arch.contains("arm64");
    }

    public PerformancePreset recommendedPreset() {
        return recommendedPreset;
    }

    public String recommendationReason() {
        return recommendationReason;
    }

    public String graphicsBackend() {
        return graphicsBackend;
    }

    public String gpuName() {
        return gpuName;
    }

    public void updateClientGraphicsInfo(String backend, String gpu) {
        if (backend != null && !backend.isBlank()) {
            this.graphicsBackend = backend;
        }
        if (gpu != null && !gpu.isBlank()) {
            this.gpuName = gpu;
        }
    }

    public boolean isHighCoreDesktop() {
        return !dedicatedServer && !isIntelMac() && cpuCores >= 12;
    }

    /**
     * Computes a hardware-aware background worker thread budget: avoids starving the render thread
     * or causing thermal throttling on Intel Macs and low-core laptops while letting high-core
     * desktop CPUs (e.g. 16-thread 9800X3D) stream Survival/Voxy chunks at full speed.
     */
    public int recommendedWorkerThreads() {
        if (isIntelMac()) {
            return Math.max(1, Math.min(2, cpuCores / 3));
        }
        if (cpuCores <= 4) {
            return 1;
        }
        if (cpuCores <= 8) {
            return Math.max(2, cpuCores / 2 - 1);
        }
        if (cpuCores >= 12) {
            // Reserve 4 threads for Main Render + Integrated Server + Audio + GPU Driver
            return Math.min(14, Math.max(8, cpuCores - 4));
        }
        return Math.min(8, Math.max(4, cpuCores / 2));
    }

    public int recommendedServerIoThreads() {
        if (isIntelMac() || cpuCores <= 4) {
            return 1;
        }
        if (cpuCores <= 8) {
            return 2;
        }
        if (cpuCores >= 12) {
            return Math.min(8, Math.max(4, cpuCores / 2));
        }
        return Math.min(4, cpuCores / 4);
    }

    public int recommendedOcclusionWorkers() {
        return isHighCoreDesktop() ? 2 : 1;
    }

    public String platformLabel() {
        if (isIntelMac()) {
            return "Intel Mac (" + osArch + ")";
        }
        if (isAppleSiliconMac()) {
            return "Apple Silicon Mac (" + osArch + ")";
        }
        return osFamily.label() + " (" + osArch + ")";
    }

    public String summaryLine() {
        return "%s | %d threads | %d MB max heap | Auto -> %s (%s)".formatted(
            platformLabel(),
            cpuCores,
            maxHeapMb,
            recommendedPreset.displayName(),
            recommendationReason
        );
    }
}
