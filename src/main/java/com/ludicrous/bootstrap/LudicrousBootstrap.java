package com.ludicrous.bootstrap;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.config.LudicrousConfig;
import com.ludicrous.config.PerformancePreset;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Central bootstrap coordinator shared between {@link LudicrousMixinPlugin}, entrypoints,
 * and the in-game settings screen. Safe on both client and dedicated server.
 */
public final class LudicrousBootstrap {
    private static volatile boolean initialized;
    private static volatile HardwareProfile hardwareProfile;
    private static volatile CompatMatrix.CompatReport compatReport;
    private static volatile LudicrousConfig config;
    private static volatile Path configPath;
    private static volatile boolean masterEnabled = true;
    private static final LudicrousRuntimeMetrics METRICS = new LudicrousRuntimeMetrics();

    private LudicrousBootstrap() {
    }

    public static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }
        FabricLoader loader = FabricLoader.getInstance();
        boolean dedicatedServer = loader.getEnvironmentType() == EnvType.SERVER;
        Set<String> loadedModIds = loader.getAllMods().stream()
            .map(mod -> mod.getMetadata().getId())
            .collect(Collectors.toUnmodifiableSet());
        Path resolvedConfigPath = loader.getConfigDir().resolve(LudicrousConstants.CONFIG_FILE_NAME);
        initializeWith(dedicatedServer, loadedModIds, resolvedConfigPath);
    }

    /**
     * Explicit initialization entrypoint used by both Fabric runtime and headless unit tests.
     */
    public static synchronized void initializeWith(
        boolean dedicatedServer,
        Set<String> loadedModIds,
        Path targetConfigPath
    ) {
        hardwareProfile = HardwareDetector.detectCurrent(dedicatedServer, loadedModIds);
        compatReport = CompatMatrix.evaluate(loadedModIds);
        configPath = targetConfigPath;
        config = LudicrousConfig.load(targetConfigPath, hardwareProfile.recommendedPreset());
        masterEnabled = config.general.masterEnabled;
        initialized = true;

        logStartupBanner();
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static boolean isMasterEnabled() {
        return masterEnabled;
    }

    public static HardwareProfile hardwareProfile() {
        ensureInitialized();
        return hardwareProfile;
    }

    public static CompatMatrix.CompatReport compatReport() {
        ensureInitialized();
        return compatReport;
    }

    public static LudicrousConfig config() {
        ensureInitialized();
        return config;
    }

    public static Path configPath() {
        ensureInitialized();
        return configPath;
    }

    public static LudicrousRuntimeMetrics metrics() {
        return METRICS;
    }

    public static PerformancePreset effectivePreset() {
        ensureInitialized();
        return config.effectivePreset(hardwareProfile.recommendedPreset());
    }

    public static int effectiveWorkerThreads() {
        ensureInitialized();
        int explicit = config.tick.workerThreadCap;
        return explicit > 0 ? explicit : hardwareProfile.recommendedWorkerThreads();
    }

    public static int effectiveServerIoThreads() {
        ensureInitialized();
        int explicit = config.server.serverIoThreads;
        return explicit > 0 ? explicit : hardwareProfile.recommendedServerIoThreads();
    }

    public static synchronized void saveUpdatedConfig(LudicrousConfig updated) {
        ensureInitialized();
        updated.sanitize();
        config = updated;
        masterEnabled = config.general.masterEnabled;
        config.save(configPath);
        LudicrousConstants.LOGGER.info(
            "Saved Ludicrous config (master={} | preset={} -> effective={})",
            masterEnabled ? "ON" : "OFF",
            config.general.preset,
            effectivePreset()
        );
    }

    public static ModuleRuntimeState evaluateModuleState(OptimizationModule module) {
        ensureInitialized();
        boolean dedicatedServer = hardwareProfile.isDedicatedServer();
        if (dedicatedServer && module.side() == OptimizationSide.CLIENT) {
            return ModuleRuntimeState.INACTIVE_WRONG_SIDE;
        }
        if (config.general.autoCompatYielding && compatReport.isYielded(module)) {
            return ModuleRuntimeState.YIELDED_TO_MOD;
        }
        if (!config.isModuleEnabled(module)) {
            return ModuleRuntimeState.DISABLED_BY_USER;
        }
        return module.isImplemented()
            ? ModuleRuntimeState.ACTIVE
            : ModuleRuntimeState.CONFIGURED_UPCOMING;
    }

    public static Map<ModuleRuntimeState, Integer> countModulesByState() {
        ensureInitialized();
        Map<ModuleRuntimeState, Integer> counts = new EnumMap<>(ModuleRuntimeState.class);
        for (ModuleRuntimeState state : ModuleRuntimeState.values()) {
            counts.put(state, 0);
        }
        for (OptimizationModule module : OptimizationModule.values()) {
            ModuleRuntimeState state = evaluateModuleState(module);
            counts.put(state, counts.get(state) + 1);
        }
        return counts;
    }

    public static boolean shouldApplyModuleMixin(OptimizationModule module) {
        ModuleRuntimeState state = evaluateModuleState(module);
        return state == ModuleRuntimeState.ACTIVE || state == ModuleRuntimeState.CONFIGURED_UPCOMING;
    }

    /**
     * Generates a clean plain-text diagnostics report suitable for bug reports, Spark benchmark notes,
     * or copying to clipboard from the in-game settings screen.
     */
    public static String buildDiagnosticsReport() {
        ensureInitialized();
        Map<ModuleRuntimeState, Integer> counts = countModulesByState();
        StringBuilder sb = new StringBuilder();
        sb.append("=== Ludicrous Diagnostics ===\n");
        sb.append("Hardware: ").append(hardwareProfile.summaryLine()).append('\n');
        sb.append("Graphics: ").append(hardwareProfile.graphicsBackend())
            .append(" (").append(hardwareProfile.gpuName()).append(")\n");
        sb.append("Preset: ").append(config.general.preset.displayName())
            .append(" -> Effective: ").append(effectivePreset().displayName()).append('\n');
        sb.append("Master Switch: ").append(config.general.masterEnabled ? "ON" : "OFF")
            .append(" | Auto-Compat Yielding: ").append(config.general.autoCompatYielding ? "ON" : "OFF").append('\n');
        sb.append("Worker Threads: ").append(effectiveWorkerThreads())
            .append(" | Server I/O Threads: ").append(effectiveServerIoThreads()).append('\n');
        sb.append("Companions: ").append(compatReport.companionsSummary()).append('\n');
        sb.append("Modules: ")
            .append(counts.get(ModuleRuntimeState.ACTIVE)).append(" active, ")
            .append(counts.get(ModuleRuntimeState.CONFIGURED_UPCOMING)).append(" configured (upcoming milestones), ")
            .append(counts.get(ModuleRuntimeState.YIELDED_TO_MOD)).append(" auto-yielded, ")
            .append(counts.get(ModuleRuntimeState.DISABLED_BY_USER)).append(" disabled\n");

        if (!compatReport.yieldedModules().isEmpty()) {
            sb.append("Auto-Yielded Modules:\n");
            for (var entry : compatReport.yieldedModules().entrySet()) {
                sb.append("  - ").append(entry.getKey().displayName())
                    .append(" -> ").append(String.join(", ", entry.getValue())).append('\n');
            }
        }
        sb.append("Live Counters: ").append(METRICS.snapshot().f3CompactSummary()).append('\n');
        sb.append("Config Path: ").append(configPath).append('\n');
        return sb.toString();
    }

    private static void logStartupBanner() {
        LudicrousConstants.LOGGER.info(
            "Ludicrous bootstrap ready | {} | Preset: {} -> {} | Workers: {} | Companions: {}",
            hardwareProfile.platformLabel(),
            config.general.preset.id(),
            effectivePreset().id(),
            effectiveWorkerThreads(),
            compatReport.companionsSummary()
        );
        if (!compatReport.yieldedModules().isEmpty() && config.general.autoCompatYielding) {
            LudicrousConstants.LOGGER.info(
                "Auto-compat yielded {} overlapping module(s) to installed optimization mods.",
                compatReport.yieldedModules().size()
            );
        }
        if (config.general.verboseStartupLog) {
            for (String line : buildDiagnosticsReport().split("\n")) {
                LudicrousConstants.LOGGER.info("[Diagnostics] {}", line);
            }
        }
    }
}
