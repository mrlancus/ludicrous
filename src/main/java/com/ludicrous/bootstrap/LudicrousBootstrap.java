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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Central bootstrap coordinator shared between {@link LudicrousMixinPlugin}, entrypoints,
 * and the in-game settings screen. Safe on both client and dedicated server.
 *
 * <p>All hot-path getters ({@link #config()}, {@link #isMasterEnabled()}, {@link #hardwareProfile()},
 * {@link #compatReport()}) use lock-free {@code volatile} reads with zero monitor acquisition once
 * bootstrap completes.
 */
public final class LudicrousBootstrap {
    private static volatile boolean initialized;
    private static volatile HardwareProfile hardwareProfile;
    private static volatile CompatMatrix.CompatReport compatReport;
    private static volatile LudicrousConfig config;
    private static volatile Path configPath;
    private static volatile boolean masterEnabled = true;
    private static volatile boolean liveBenchmarkPaused;
    private static volatile boolean createOrFlywheelLoaded;

    // Flat single-load hot-path flags (reduces millions/sec mixin checks from 2 volatile loads + 2 derefs to 1 load)
    public static volatile boolean fastLightActive = true;
    public static volatile boolean fastVoxelMathActive = true;
    public static volatile boolean fastWorldgenActive = true;
    public static volatile boolean fastVarIntActive = true;
    public static volatile boolean entityCollisionBroadPhaseActive = true;
    public static volatile boolean guiTextCacheActive = true;
    public static volatile boolean entityShadowFastPathActive = true;
    public static volatile boolean environmentBiomeCacheActive = true;
    public static volatile boolean frustumCullBlockEntitiesActive = true;
    public static volatile boolean asyncOcclusionActive = true;
    public static volatile boolean blockEntityOcclusionActive = true;
    public static volatile boolean particleOcclusionActive = true;
    public static volatile boolean immediateBatchingActive = true;
    public static volatile boolean hotPathAllocCutsActive = true;
    public static volatile boolean irisShadowPassCullingActive = true;
    public static volatile boolean irisReversedZShadowFixActive = true;
    public static volatile boolean photonShaderOptimizerActive = true;

    private static final AtomicInteger FONT_RELOAD_EPOCH = new AtomicInteger(0);
    private static final LudicrousRuntimeMetrics METRICS = new LudicrousRuntimeMetrics();
    private static final Object INIT_LOCK = new Object();

    private LudicrousBootstrap() {
    }

    /**
     * Lock-free fast path once initialized; only acquires {@link #INIT_LOCK} on cold startup.
     */
    public static void ensureInitialized() {
        if (initialized) {
            return;
        }
        initializeSlow();
    }

    private static void initializeSlow() {
        synchronized (INIT_LOCK) {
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
    }

    /**
     * Explicit initialization entrypoint used by both Fabric runtime and headless unit tests.
     */
    public static void initializeWith(
        boolean dedicatedServer,
        Set<String> loadedModIds,
        Path targetConfigPath
    ) {
        synchronized (INIT_LOCK) {
            HardwareProfile profile = HardwareDetector.detectCurrent(dedicatedServer, loadedModIds);
            CompatMatrix.CompatReport report = CompatMatrix.evaluate(loadedModIds);
            LudicrousConfig loadedConfig = LudicrousConfig.load(targetConfigPath, profile.recommendedPreset());

            hardwareProfile = profile;
            compatReport = report;
            createOrFlywheelLoaded = report.isCreateOrFlywheelLoaded();
            configPath = targetConfigPath;
            liveBenchmarkPaused = false;
            masterEnabled = loadedConfig.general.masterEnabled;
            refreshHotFlags(loadedConfig);
            config = loadedConfig;
            initialized = true;

            logStartupBanner();
        }
    }

    private static void refreshHotFlags(LudicrousConfig cfg) {
        boolean on = cfg != null && cfg.general.masterEnabled && !liveBenchmarkPaused;
        fastLightActive = on && cfg.memory.fastLightEngine;
        fastVoxelMathActive = on && cfg.memory.fastVoxelShapeMath;
        fastWorldgenActive = on && cfg.memory.fastWorldgenNoise;
        fastVarIntActive = on && cfg.server.fastNetworkVarInt;
        entityCollisionBroadPhaseActive = on && cfg.server.chunkSliceCollisionBroadPhase;
        guiTextCacheActive = on && cfg.render.guiTextAndFontCache;
        entityShadowFastPathActive = on && cfg.render.entityShadowFastPath;
        environmentBiomeCacheActive = on && cfg.tick.environmentBiomeCache;
        frustumCullBlockEntitiesActive = on && cfg.culling.frustumCullBlockEntities;
        asyncOcclusionActive = on && cfg.culling.asyncOcclusionCulling;
        blockEntityOcclusionActive = on && cfg.culling.cullBlockEntities;
        particleOcclusionActive = on && cfg.culling.cullParticles;
        immediateBatchingActive = on && cfg.render.immediateModeBatching;
        hotPathAllocCutsActive = on && cfg.memory.hotPathAllocationCuts;
        irisShadowPassCullingActive = on && cfg.render.irisShadowPassCulling;
        irisReversedZShadowFixActive = on && cfg.render.irisReversedZShadowFix;
        photonShaderOptimizerActive = on && cfg.render.photonShaderOptimizer;
    }

    public static boolean isInitialized() {
        return initialized;
    }

    public static boolean isMasterEnabled() {
        return masterEnabled && !liveBenchmarkPaused;
    }

    public static boolean isLiveBenchmarkPaused() {
        return liveBenchmarkPaused;
    }

    /**
     * Ephemeral in-memory live A/B pause toggle (used by F9). Never writes {@code masterEnabled=false}
     * to disk so startup-only mixins stay loaded on the next launch.
     */
    public static boolean toggleLivePause() {
        synchronized (INIT_LOCK) {
            ensureInitialized();
            if (!masterEnabled) {
                // If user disabled Master in Mod Menu, F9 re-enables it cleanly
                LudicrousConfig updated = config.copy();
                updated.general.masterEnabled = true;
                liveBenchmarkPaused = false;
                saveUpdatedConfig(updated);
                return true;
            }
            liveBenchmarkPaused = !liveBenchmarkPaused;
            refreshHotFlags(config);
            return !liveBenchmarkPaused;
        }
    }

    public static boolean isCreateOrFlywheelLoaded() {
        return createOrFlywheelLoaded;
    }

    public static int fontReloadEpoch() {
        return FONT_RELOAD_EPOCH.get();
    }

    public static int bumpFontReloadEpoch() {
        return FONT_RELOAD_EPOCH.incrementAndGet();
    }

    public static HardwareProfile hardwareProfile() {
        HardwareProfile profile = hardwareProfile;
        if (profile != null) {
            return profile;
        }
        ensureInitialized();
        return hardwareProfile;
    }

    public static CompatMatrix.CompatReport compatReport() {
        CompatMatrix.CompatReport report = compatReport;
        if (report != null) {
            return report;
        }
        ensureInitialized();
        return compatReport;
    }

    public static LudicrousConfig config() {
        LudicrousConfig cfg = config;
        if (cfg != null) {
            return cfg;
        }
        ensureInitialized();
        return config;
    }

    public static Path configPath() {
        Path path = configPath;
        if (path != null) {
            return path;
        }
        ensureInitialized();
        return configPath;
    }

    public static LudicrousRuntimeMetrics metrics() {
        return METRICS;
    }

    public static PerformancePreset effectivePreset() {
        LudicrousConfig cfg = config();
        return cfg.effectivePreset(hardwareProfile().recommendedPreset());
    }

    public static int effectiveWorkerThreads() {
        LudicrousConfig cfg = config();
        int explicit = cfg.tick.workerThreadCap;
        return explicit > 0 ? explicit : hardwareProfile().recommendedWorkerThreads();
    }

    public static int effectiveServerIoThreads() {
        LudicrousConfig cfg = config();
        int explicit = cfg.server.serverIoThreads;
        int base = explicit > 0 ? explicit : hardwareProfile().recommendedServerIoThreads();
        return Math.min(16, Math.max(4, base));
    }

    public static void saveUpdatedConfig(LudicrousConfig updated) {
        synchronized (INIT_LOCK) {
            ensureInitialized();
            updated.sanitize();
            masterEnabled = updated.general.masterEnabled;
            if (masterEnabled) {
                liveBenchmarkPaused = false;
            }
            refreshHotFlags(updated);
            config = updated;
            updated.save(configPath);
            LudicrousConstants.LOGGER.info(
                "Saved Ludicrous config (master={} | preset={} -> effective={})",
                isMasterEnabled() ? "ON" : "OFF",
                updated.general.preset,
                effectivePreset()
            );
        }
    }

    public static ModuleRuntimeState evaluateModuleState(OptimizationModule module) {
        HardwareProfile profile = hardwareProfile();
        CompatMatrix.CompatReport report = compatReport();
        LudicrousConfig cfg = config();

        if (profile.isDedicatedServer() && module.side() == OptimizationSide.CLIENT) {
            return ModuleRuntimeState.INACTIVE_WRONG_SIDE;
        }
        if (cfg.general.autoCompatYielding && report.isYielded(module)) {
            return ModuleRuntimeState.YIELDED_TO_MOD;
        }
        if (!cfg.isModuleEnabled(module)) {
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
        HardwareProfile profile = hardwareProfile();
        CompatMatrix.CompatReport report = compatReport();
        LudicrousConfig cfg = config();
        Map<ModuleRuntimeState, Integer> counts = countModulesByState();
        StringBuilder sb = new StringBuilder();
        sb.append("=== Ludicrous Diagnostics ===\n");
        sb.append("Hardware: ").append(profile.summaryLine()).append('\n');
        sb.append("Graphics: ").append(profile.graphicsBackend())
            .append(" (").append(profile.gpuName()).append(")\n");
        sb.append("Preset: ").append(cfg.general.preset.displayName())
            .append(" -> Effective: ").append(effectivePreset().displayName()).append('\n');
        boolean masterActive = isMasterEnabled();
        String masterLabel = !cfg.general.masterEnabled
            ? "OFF (Config)"
            : (liveBenchmarkPaused ? "PAUSED (Live F9)" : "ON");
        sb.append("Master Switch: ").append(masterLabel)
            .append(" | Auto-Compat Yielding: ").append(cfg.general.autoCompatYielding ? "ON" : "OFF").append('\n');
        sb.append("Worker Threads: ").append(effectiveWorkerThreads())
            .append(" | Server I/O Threads: ").append(effectiveServerIoThreads()).append('\n');
        sb.append("Companions: ").append(report.companionsSummary()).append('\n');
        sb.append("Modules: ")
            .append(counts.get(ModuleRuntimeState.ACTIVE)).append(" active, ")
            .append(counts.get(ModuleRuntimeState.CONFIGURED_UPCOMING)).append(" upcoming, ")
            .append(counts.get(ModuleRuntimeState.YIELDED_TO_MOD)).append(" auto-yielded, ")
            .append(counts.get(ModuleRuntimeState.DISABLED_BY_USER))
            .append(masterActive ? " disabled\n" : " paused/disabled\n");

        if (!report.yieldedModules().isEmpty()) {
            sb.append("Auto-Yielded Modules:\n");
            for (var entry : report.yieldedModules().entrySet()) {
                sb.append("  - ").append(entry.getKey().displayName())
                    .append(" -> ").append(String.join(", ", entry.getValue())).append('\n');
            }
        }
        sb.append("Live Counters: ").append(METRICS.snapshot().f3CompactSummary()).append('\n');
        sb.append("Config Path: ").append(configPath()).append('\n');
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
