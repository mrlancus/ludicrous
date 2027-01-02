package com.ludicrous.bootstrap;

import com.ludicrous.config.PerformancePreset;

import java.util.Locale;
import java.util.Set;

/**
 * Pure-Java hardware and modpack-context detector that selects the best default preset
 * without touching OpenGL or client-only classes.
 */
public final class HardwareDetector {
    private static final Set<String> SKYBLOCK_MOD_IDS = Set.of(
        "skyblocker", "skyhanni", "firmament", "aaron-mod", "skyblockaddons", "sba",
        "dulkirmod-fabric", "nobaaddons", "odin", "cookies-mod", "skytils", "skyblock-pv", "coleweight"
    );

    private static final Set<String> SHADER_OR_LOD_MOD_IDS = Set.of(
        "iris", "voxy", "distanthorizons"
    );

    private HardwareDetector() {
    }

    public static HardwareProfile detectCurrent(boolean dedicatedServer, Set<String> loadedModIds) {
        String osName = System.getProperty("os.name", "unknown");
        String osArch = System.getProperty("os.arch", "unknown");
        int cpuCores = Runtime.getRuntime().availableProcessors();
        long maxHeapMb = Runtime.getRuntime().maxMemory() / (1024L * 1024L);
        return detect(osName, osArch, cpuCores, maxHeapMb, dedicatedServer, loadedModIds);
    }

    public static HardwareProfile detect(
        String osName,
        String osArch,
        int cpuCores,
        long maxHeapMb,
        boolean dedicatedServer,
        Set<String> loadedModIds
    ) {
        String safeOs = osName == null ? "unknown" : osName;
        String safeArch = osArch == null ? "unknown" : osArch;
        HardwareProfile.OsFamily osFamily = classifyOs(safeOs);
        Set<String> mods = loadedModIds == null ? Set.of() : loadedModIds;

        boolean intelMac = osFamily == HardwareProfile.OsFamily.MACOS
            && (safeArch.toLowerCase(Locale.ROOT).contains("x86_64")
                || safeArch.toLowerCase(Locale.ROOT).contains("amd64")
                || safeArch.equalsIgnoreCase("x86"));

        if (dedicatedServer) {
            return new HardwareProfile(
                osFamily, safeOs, safeArch, cpuCores, maxHeapMb, true,
                PerformancePreset.BALANCED,
                "Dedicated server environment detected"
            );
        }

        if (intelMac) {
            return new HardwareProfile(
                osFamily, safeOs, safeArch, cpuCores, maxHeapMb, false,
                PerformancePreset.POTATO_MAC,
                "Intel Mac (macOS x86_64) detected — tuned for iGPU fillrate & thermal relief"
            );
        }

        if (cpuCores <= 4 || maxHeapMb <= 1536) {
            return new HardwareProfile(
                osFamily, safeOs, safeArch, cpuCores, maxHeapMb, false,
                PerformancePreset.POTATO_MAC,
                "Low-core or low-memory laptop profile (" + cpuCores + " threads, " + maxHeapMb + " MB heap)"
            );
        }

        boolean hasSkyblockMods = mods.stream().anyMatch(SKYBLOCK_MOD_IDS::contains);
        if (hasSkyblockMods) {
            return new HardwareProfile(
                osFamily, safeOs, safeArch, cpuCores, maxHeapMb, false,
                PerformancePreset.HYPIXEL,
                "Hypixel Skyblock companion mod detected"
            );
        }

        boolean hasShadersOrLod = mods.stream().anyMatch(SHADER_OR_LOD_MOD_IDS::contains);
        if (hasShadersOrLod || (cpuCores >= 12 && maxHeapMb >= 4096)) {
            return new HardwareProfile(
                osFamily, safeOs, safeArch, cpuCores, maxHeapMb, false,
                PerformancePreset.DESKTOP,
                hasShadersOrLod
                    ? "Shader/LOD companion mod (Iris/Voxy) detected"
                    : "High-core desktop workstation detected (" + cpuCores + " threads)"
            );
        }

        if (cpuCores <= 6 && maxHeapMb <= 3072) {
            return new HardwareProfile(
                osFamily, safeOs, safeArch, cpuCores, maxHeapMb, false,
                PerformancePreset.POTATO_MAC,
                "Compact laptop profile (" + cpuCores + " threads, " + maxHeapMb + " MB heap)"
            );
        }

        return new HardwareProfile(
            osFamily, safeOs, safeArch, cpuCores, maxHeapMb, false,
            PerformancePreset.BALANCED,
            "General-purpose client hardware detected"
        );
    }

    private static HardwareProfile.OsFamily classifyOs(String osName) {
        String lower = osName.toLowerCase(Locale.ROOT);
        if (lower.contains("mac") || lower.contains("darwin")) {
            return HardwareProfile.OsFamily.MACOS;
        }
        if (lower.contains("win")) {
            return HardwareProfile.OsFamily.WINDOWS;
        }
        if (lower.contains("nux") || lower.contains("nix") || lower.contains("linux")) {
            return HardwareProfile.OsFamily.LINUX;
        }
        return HardwareProfile.OsFamily.OTHER;
    }
}
