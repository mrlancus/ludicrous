package com.ludicrous.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.OptimizationModule;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

/**
 * Gson-backed configuration for Ludicrous stored at {@code config/ludicrous.json}.
 * Requires zero external config libraries and supports rich per-subsystem customization + presets.
 */
public final class LudicrousConfig {
    public static final int CURRENT_SCHEMA_VERSION = 3;

    private static final Gson GSON = new GsonBuilder()
        .setPrettyPrinting()
        .disableHtmlEscaping()
        .create();

    public int schemaVersion = CURRENT_SCHEMA_VERSION;
    public GeneralSettings general = new GeneralSettings();
    public TickSettings tick = new TickSettings();
    public MemorySettings memory = new MemorySettings();
    public CullingSettings culling = new CullingSettings();
    public HypixelSettings hypixel = new HypixelSettings();
    public RenderSettings render = new RenderSettings();
    public ServerSettings server = new ServerSettings();

    public static final class GeneralSettings {
        public PerformancePreset preset = PerformancePreset.AUTO;
        public boolean masterEnabled = true;
        public boolean autoCompatYielding = true;
        public boolean showF3DebugLine = true;
        public boolean showHudOverlay = false;
        public boolean verboseStartupLog = false;
        public QuickToggleKey liveToggleKey = QuickToggleKey.F9;

        public GeneralSettings copy() {
            GeneralSettings c = new GeneralSettings();
            c.preset = this.preset;
            c.masterEnabled = this.masterEnabled;
            c.autoCompatYielding = this.autoCompatYielding;
            c.showF3DebugLine = this.showF3DebugLine;
            c.showHudOverlay = this.showHudOverlay;
            c.verboseStartupLog = this.verboseStartupLog;
            c.liveToggleKey = this.liveToggleKey;
            return c;
        }
    }

    public static final class TickSettings {
        public boolean lightmapCaching = true;
        public boolean skipIdleDebugRenderers = true;
        public boolean backgroundFpsThrottling = true;
        public int unfocusedFpsLimit = 15;
        public int minimizedFpsLimit = 1;
        public boolean workerThreadGovernor = true;
        /** 0 = automatic hardware-based thread budget; 1..16 = explicit cap. */
        public int workerThreadCap = 0;
        public boolean environmentBiomeCache = true;

        public TickSettings copy() {
            TickSettings c = new TickSettings();
            c.lightmapCaching = this.lightmapCaching;
            c.skipIdleDebugRenderers = this.skipIdleDebugRenderers;
            c.backgroundFpsThrottling = this.backgroundFpsThrottling;
            c.unfocusedFpsLimit = this.unfocusedFpsLimit;
            c.minimizedFpsLimit = this.minimizedFpsLimit;
            c.workerThreadGovernor = this.workerThreadGovernor;
            c.workerThreadCap = this.workerThreadCap;
            c.environmentBiomeCache = this.environmentBiomeCache;
            return c;
        }

        public boolean sameTuningAs(TickSettings o) {
            return lightmapCaching == o.lightmapCaching
                && skipIdleDebugRenderers == o.skipIdleDebugRenderers
                && backgroundFpsThrottling == o.backgroundFpsThrottling
                && unfocusedFpsLimit == o.unfocusedFpsLimit
                && minimizedFpsLimit == o.minimizedFpsLimit
                && workerThreadGovernor == o.workerThreadGovernor
                && workerThreadCap == o.workerThreadCap
                && environmentBiomeCache == o.environmentBiomeCache;
        }
    }

    public static final class MemorySettings {
        public boolean blockStateTableDeduplication = true;
        public boolean hotPathAllocationCuts = true;
        public boolean fastVoxelShapeMath = true;
        public boolean compactTrigLookup = true;
        public boolean fastLightEngine = true;
        public boolean fastWorldgenNoise = true;

        public MemorySettings copy() {
            MemorySettings c = new MemorySettings();
            c.blockStateTableDeduplication = this.blockStateTableDeduplication;
            c.hotPathAllocationCuts = this.hotPathAllocationCuts;
            c.fastVoxelShapeMath = this.fastVoxelShapeMath;
            c.compactTrigLookup = this.compactTrigLookup;
            c.fastLightEngine = this.fastLightEngine;
            c.fastWorldgenNoise = this.fastWorldgenNoise;
            return c;
        }

        public boolean sameTuningAs(MemorySettings o) {
            return blockStateTableDeduplication == o.blockStateTableDeduplication
                && hotPathAllocationCuts == o.hotPathAllocationCuts
                && fastVoxelShapeMath == o.fastVoxelShapeMath
                && compactTrigLookup == o.compactTrigLookup
                && fastLightEngine == o.fastLightEngine
                && fastWorldgenNoise == o.fastWorldgenNoise;
        }
    }

    public static final class CullingSettings {
        public boolean asyncOcclusionCulling = true;
        public int occlusionTraceDistance = 128;
        public int closeSafetyRadius = 6;
        public boolean exemptGlowingEntities = true;
        public boolean cullBlockEntities = true;
        public boolean frustumCullBlockEntities = true;
        public boolean cullParticles = true;
        public boolean cullSignBackfaces = true;
        public boolean cullItemFrameBackfaces = true;
        public LeafCullingMode leafCullingMode = LeafCullingMode.CHECKERED;

        public CullingSettings copy() {
            CullingSettings c = new CullingSettings();
            c.asyncOcclusionCulling = this.asyncOcclusionCulling;
            c.occlusionTraceDistance = this.occlusionTraceDistance;
            c.closeSafetyRadius = this.closeSafetyRadius;
            c.exemptGlowingEntities = this.exemptGlowingEntities;
            c.cullBlockEntities = this.cullBlockEntities;
            c.frustumCullBlockEntities = this.frustumCullBlockEntities;
            c.cullParticles = this.cullParticles;
            c.cullSignBackfaces = this.cullSignBackfaces;
            c.cullItemFrameBackfaces = this.cullItemFrameBackfaces;
            c.leafCullingMode = this.leafCullingMode;
            return c;
        }

        public boolean sameTuningAs(CullingSettings o) {
            return asyncOcclusionCulling == o.asyncOcclusionCulling
                && occlusionTraceDistance == o.occlusionTraceDistance
                && closeSafetyRadius == o.closeSafetyRadius
                && exemptGlowingEntities == o.exemptGlowingEntities
                && cullBlockEntities == o.cullBlockEntities
                && frustumCullBlockEntities == o.frustumCullBlockEntities
                && cullParticles == o.cullParticles
                && cullSignBackfaces == o.cullSignBackfaces
                && cullItemFrameBackfaces == o.cullItemFrameBackfaces
                && leafCullingMode == o.leafCullingMode;
        }
    }

    public static final class HypixelSettings {
        public boolean armorStandHologramFastPath = true;
        public boolean hologramGlyphLayoutCache = true;
        public int hologramCacheMaxEntries = 1024;
        public boolean skyblockModSafetyExemptions = true;

        public HypixelSettings copy() {
            HypixelSettings c = new HypixelSettings();
            c.armorStandHologramFastPath = this.armorStandHologramFastPath;
            c.hologramGlyphLayoutCache = this.hologramGlyphLayoutCache;
            c.hologramCacheMaxEntries = this.hologramCacheMaxEntries;
            c.skyblockModSafetyExemptions = this.skyblockModSafetyExemptions;
            return c;
        }

        public boolean sameTuningAs(HypixelSettings o) {
            return armorStandHologramFastPath == o.armorStandHologramFastPath
                && hologramGlyphLayoutCache == o.hologramGlyphLayoutCache
                && hologramCacheMaxEntries == o.hologramCacheMaxEntries
                && skyblockModSafetyExemptions == o.skyblockModSafetyExemptions;
        }
    }

    public static final class RenderSettings {
        public boolean immediateModeBatching = true;
        public boolean guiTextAndFontCache = true;
        public boolean staticBlockEntityFastPath = true;
        public boolean entityShadowFastPath = true;
        public boolean irisShadowPassCulling = true;
        public int irisShadowTinyEntityDistance = 32;
        public int irisShadowBlockEntityDistance = 64;
        public boolean irisReversedZShadowFix = true;
        public boolean photonShaderOptimizer = true;
        public boolean photonTurboMode = false;

        public RenderSettings copy() {
            RenderSettings c = new RenderSettings();
            c.immediateModeBatching = this.immediateModeBatching;
            c.guiTextAndFontCache = this.guiTextAndFontCache;
            c.staticBlockEntityFastPath = this.staticBlockEntityFastPath;
            c.entityShadowFastPath = this.entityShadowFastPath;
            c.irisShadowPassCulling = this.irisShadowPassCulling;
            c.irisShadowTinyEntityDistance = this.irisShadowTinyEntityDistance;
            c.irisShadowBlockEntityDistance = this.irisShadowBlockEntityDistance;
            c.irisReversedZShadowFix = this.irisReversedZShadowFix;
            c.photonShaderOptimizer = this.photonShaderOptimizer;
            c.photonTurboMode = this.photonTurboMode;
            return c;
        }

        public boolean sameTuningAs(RenderSettings o) {
            return immediateModeBatching == o.immediateModeBatching
                && guiTextAndFontCache == o.guiTextAndFontCache
                && staticBlockEntityFastPath == o.staticBlockEntityFastPath
                && entityShadowFastPath == o.entityShadowFastPath
                && irisShadowPassCulling == o.irisShadowPassCulling
                && irisShadowTinyEntityDistance == o.irisShadowTinyEntityDistance
                && irisShadowBlockEntityDistance == o.irisShadowBlockEntityDistance
                && irisReversedZShadowFix == o.irisReversedZShadowFix
                && photonShaderOptimizer == o.photonShaderOptimizer
                && photonTurboMode == o.photonTurboMode;
        }
    }

    public static final class ServerSettings {
        public boolean hopperInventoryCaching = true;
        public boolean randomTickSectionBitmasks = true;
        public boolean poiLookupCache = true;
        public boolean chunkSliceCollisionBroadPhase = true;
        public boolean asyncChunkRegionIo = true;
        public boolean fastNetworkVarInt = true;
        /** 0 = automatic hardware-governed I/O worker count; 1..8 = explicit count. */
        public int serverIoThreads = 0;

        public ServerSettings copy() {
            ServerSettings c = new ServerSettings();
            c.hopperInventoryCaching = this.hopperInventoryCaching;
            c.randomTickSectionBitmasks = this.randomTickSectionBitmasks;
            c.poiLookupCache = this.poiLookupCache;
            c.chunkSliceCollisionBroadPhase = this.chunkSliceCollisionBroadPhase;
            c.asyncChunkRegionIo = this.asyncChunkRegionIo;
            c.fastNetworkVarInt = this.fastNetworkVarInt;
            c.serverIoThreads = this.serverIoThreads;
            return c;
        }

        public boolean sameTuningAs(ServerSettings o) {
            return hopperInventoryCaching == o.hopperInventoryCaching
                && randomTickSectionBitmasks == o.randomTickSectionBitmasks
                && poiLookupCache == o.poiLookupCache
                && chunkSliceCollisionBroadPhase == o.chunkSliceCollisionBroadPhase
                && asyncChunkRegionIo == o.asyncChunkRegionIo
                && fastNetworkVarInt == o.fastNetworkVarInt
                && serverIoThreads == o.serverIoThreads;
        }
    }

    public static LudicrousConfig createForPreset(PerformancePreset selectedPreset, PerformancePreset autoRecommended) {
        LudicrousConfig config = new LudicrousConfig();
        config.applyPreset(selectedPreset, autoRecommended);
        return config;
    }

    /**
     * Applies a curated performance preset cleanly, updating all tuning knobs while preserving
     * user UI preferences (HUD overlay, F3 debug line, startup log verbosity, and compat yielding).
     */
    public void applyPreset(PerformancePreset selectedPreset, PerformancePreset autoRecommended) {
        PerformancePreset safeSelected = selectedPreset == null ? PerformancePreset.AUTO : selectedPreset;
        if (safeSelected == PerformancePreset.CUSTOM) {
            this.general.preset = PerformancePreset.CUSTOM;
            return;
        }
        PerformancePreset effective = resolveEffectivePreset(safeSelected, autoRecommended);
        this.general.preset = safeSelected;

        // Baseline: enable safe core systems
        this.tick.lightmapCaching = true;
        this.tick.skipIdleDebugRenderers = true;
        this.tick.backgroundFpsThrottling = true;
        this.tick.workerThreadGovernor = true;
        this.tick.workerThreadCap = 0;
        this.tick.environmentBiomeCache = true;

        this.memory.blockStateTableDeduplication = true;
        this.memory.hotPathAllocationCuts = true;
        this.memory.fastVoxelShapeMath = true;
        this.memory.compactTrigLookup = true;
        this.memory.fastLightEngine = true;
        this.memory.fastWorldgenNoise = true;

        this.culling.exemptGlowingEntities = true;
        this.hypixel.skyblockModSafetyExemptions = true;

        this.server.hopperInventoryCaching = true;
        this.server.randomTickSectionBitmasks = true;
        this.server.poiLookupCache = true;
        this.server.chunkSliceCollisionBroadPhase = true;
        this.server.asyncChunkRegionIo = true;
        this.server.fastNetworkVarInt = true;
        this.server.serverIoThreads = 0;

        switch (effective) {
            case POTATO_MAC -> {
                this.tick.unfocusedFpsLimit = 15;
                this.tick.minimizedFpsLimit = 1;
                this.culling.asyncOcclusionCulling = true;
                this.culling.occlusionTraceDistance = 96;
                this.culling.closeSafetyRadius = 6;
                this.culling.cullBlockEntities = true;
                this.culling.frustumCullBlockEntities = true;
                this.culling.cullParticles = true;
                this.culling.cullSignBackfaces = true;
                this.culling.cullItemFrameBackfaces = true;
                this.culling.leafCullingMode = LeafCullingMode.DEPTH_2;
                this.hypixel.armorStandHologramFastPath = true;
                this.hypixel.hologramGlyphLayoutCache = true;
                this.hypixel.hologramCacheMaxEntries = 1024;
                this.render.immediateModeBatching = true;
                this.render.guiTextAndFontCache = true;
                this.render.staticBlockEntityFastPath = true;
                this.render.entityShadowFastPath = true;
                this.render.irisShadowPassCulling = true;
                this.render.irisShadowTinyEntityDistance = 24;
                this.render.irisShadowBlockEntityDistance = 48;
                this.render.irisReversedZShadowFix = true;
                this.render.photonShaderOptimizer = true;
                this.render.photonTurboMode = false;
            }
            case HYPIXEL -> {
                this.tick.unfocusedFpsLimit = 20;
                this.tick.minimizedFpsLimit = 2;
                this.culling.asyncOcclusionCulling = true;
                this.culling.occlusionTraceDistance = 128;
                this.culling.closeSafetyRadius = 8;
                this.culling.cullBlockEntities = true;
                this.culling.frustumCullBlockEntities = true;
                this.culling.cullParticles = true;
                this.culling.cullSignBackfaces = true;
                this.culling.cullItemFrameBackfaces = true;
                this.culling.leafCullingMode = LeafCullingMode.CHECKERED;
                this.hypixel.armorStandHologramFastPath = true;
                this.hypixel.hologramGlyphLayoutCache = true;
                this.hypixel.hologramCacheMaxEntries = 2048;
                this.render.immediateModeBatching = true;
                this.render.guiTextAndFontCache = true;
                this.render.staticBlockEntityFastPath = true;
                this.render.entityShadowFastPath = true;
                this.render.irisShadowPassCulling = true;
                this.render.irisShadowTinyEntityDistance = 24;
                this.render.irisShadowBlockEntityDistance = 48;
                this.render.irisReversedZShadowFix = true;
                this.render.photonShaderOptimizer = true;
                this.render.photonTurboMode = false;
            }
            case DESKTOP -> {
                this.tick.unfocusedFpsLimit = 30;
                this.tick.minimizedFpsLimit = 5;
                this.culling.asyncOcclusionCulling = true;
                this.culling.occlusionTraceDistance = 192;
                this.culling.closeSafetyRadius = 8;
                this.culling.cullBlockEntities = true;
                this.culling.frustumCullBlockEntities = true;
                this.culling.cullParticles = true;
                this.culling.cullSignBackfaces = true;
                this.culling.cullItemFrameBackfaces = true;
                this.culling.leafCullingMode = LeafCullingMode.HOLLOW;
                this.hypixel.armorStandHologramFastPath = true;
                this.hypixel.hologramGlyphLayoutCache = true;
                this.hypixel.hologramCacheMaxEntries = 2048;
                this.render.immediateModeBatching = true;
                this.render.guiTextAndFontCache = true;
                this.render.staticBlockEntityFastPath = true;
                this.render.entityShadowFastPath = true;
                this.render.irisShadowPassCulling = true;
                this.render.irisShadowTinyEntityDistance = 32;
                this.render.irisShadowBlockEntityDistance = 64;
                this.render.irisReversedZShadowFix = true;
                this.render.photonShaderOptimizer = true;
                this.render.photonTurboMode = false;
            }
            case ULTRA_SAFE -> {
                this.tick.unfocusedFpsLimit = 30;
                this.tick.minimizedFpsLimit = 5;
                this.tick.environmentBiomeCache = false;
                this.culling.asyncOcclusionCulling = false;
                this.culling.occlusionTraceDistance = 128;
                this.culling.closeSafetyRadius = 8;
                this.culling.cullBlockEntities = false;
                this.culling.frustumCullBlockEntities = false;
                this.culling.cullParticles = false;
                this.culling.cullSignBackfaces = false;
                this.culling.cullItemFrameBackfaces = false;
                this.culling.leafCullingMode = LeafCullingMode.OFF;
                this.hypixel.armorStandHologramFastPath = false;
                this.hypixel.hologramGlyphLayoutCache = false;
                this.hypixel.hologramCacheMaxEntries = 512;
                this.render.immediateModeBatching = false;
                this.render.guiTextAndFontCache = true;
                this.render.staticBlockEntityFastPath = false;
                this.render.entityShadowFastPath = false;
                this.render.irisShadowPassCulling = false;
                this.render.irisShadowTinyEntityDistance = 48;
                this.render.irisShadowBlockEntityDistance = 96;
                this.render.irisReversedZShadowFix = true;
                this.render.photonShaderOptimizer = false;
                this.render.photonTurboMode = false;
            }
            case BALANCED, AUTO, CUSTOM -> {
                this.tick.unfocusedFpsLimit = 30;
                this.tick.minimizedFpsLimit = 5;
                this.culling.asyncOcclusionCulling = true;
                this.culling.occlusionTraceDistance = 128;
                this.culling.closeSafetyRadius = 6;
                this.culling.cullBlockEntities = true;
                this.culling.frustumCullBlockEntities = true;
                this.culling.cullParticles = true;
                this.culling.cullSignBackfaces = true;
                this.culling.cullItemFrameBackfaces = true;
                this.culling.leafCullingMode = LeafCullingMode.CHECKERED;
                this.hypixel.armorStandHologramFastPath = true;
                this.hypixel.hologramGlyphLayoutCache = true;
                this.hypixel.hologramCacheMaxEntries = 1024;
                this.render.immediateModeBatching = true;
                this.render.guiTextAndFontCache = true;
                this.render.staticBlockEntityFastPath = true;
                this.render.entityShadowFastPath = true;
                this.render.irisShadowPassCulling = true;
                this.render.irisShadowTinyEntityDistance = 32;
                this.render.irisShadowBlockEntityDistance = 64;
                this.render.irisReversedZShadowFix = true;
                this.render.photonShaderOptimizer = true;
                this.render.photonTurboMode = false;
            }
        }
        sanitize();
    }

    public static PerformancePreset resolveEffectivePreset(PerformancePreset selected, PerformancePreset autoRecommended) {
        PerformancePreset fallback = (autoRecommended == null || autoRecommended == PerformancePreset.AUTO || autoRecommended == PerformancePreset.CUSTOM)
            ? PerformancePreset.BALANCED
            : autoRecommended;
        if (selected == null || selected == PerformancePreset.AUTO) {
            return fallback;
        }
        return selected;
    }

    public PerformancePreset effectivePreset(PerformancePreset autoRecommended) {
        return resolveEffectivePreset(this.general.preset, autoRecommended);
    }

    /**
     * Checks if all performance tuning fields match the specified template preset.
     */
    public boolean matchesTemplate(PerformancePreset template, PerformancePreset autoRecommended) {
        if (template == PerformancePreset.CUSTOM) {
            return false;
        }
        LudicrousConfig ref = createForPreset(template, autoRecommended);
        return this.tick.sameTuningAs(ref.tick)
            && this.memory.sameTuningAs(ref.memory)
            && this.culling.sameTuningAs(ref.culling)
            && this.hypixel.sameTuningAs(ref.hypixel)
            && this.render.sameTuningAs(ref.render)
            && this.server.sameTuningAs(ref.server);
    }

    /**
     * Updates {@code general.preset} to {@link PerformancePreset#CUSTOM} if tuning fields no longer
     * match the currently selected template preset.
     */
    public void syncPresetAfterManualEdit(PerformancePreset autoRecommended) {
        if (this.general.preset != PerformancePreset.CUSTOM && !matchesTemplate(this.general.preset, autoRecommended)) {
            this.general.preset = PerformancePreset.CUSTOM;
        }
    }

    public boolean isModuleEnabled(OptimizationModule module) {
        if (!general.masterEnabled) {
            return false;
        }
        return switch (module) {
            case LIGHTMAP_CACHING -> tick.lightmapCaching;
            case IDLE_DEBUG_SKIP -> tick.skipIdleDebugRenderers;
            case BACKGROUND_FPS_THROTTLER -> tick.backgroundFpsThrottling;
            case WORKER_THREAD_GOVERNOR -> tick.workerThreadGovernor;
            case ENVIRONMENT_BIOME_CACHE -> tick.environmentBiomeCache;
            case BLOCKSTATE_TABLE_DEDUP -> memory.blockStateTableDeduplication;
            case HOT_PATH_ALLOCATION_CUTS -> memory.hotPathAllocationCuts;
            case FAST_VOXEL_SHAPE_MATH -> memory.fastVoxelShapeMath;
            case COMPACT_TRIG_LOOKUP -> memory.compactTrigLookup;
            case FAST_LIGHT_ENGINE -> memory.fastLightEngine;
            case FAST_WORLDGEN_NOISE -> memory.fastWorldgenNoise;
            case ASYNC_OCCLUSION_CULLING -> culling.asyncOcclusionCulling;
            case BLOCK_ENTITY_CULLING -> culling.cullBlockEntities;
            case BLOCK_ENTITY_FRUSTUM_CULLING -> culling.frustumCullBlockEntities;
            case PARTICLE_CULLING -> culling.cullParticles;
            case SIGN_BACKFACE_CULLING -> culling.cullSignBackfaces;
            case ITEM_FRAME_BACKFACE_CULLING -> culling.cullItemFrameBackfaces;
            case LEAF_FACE_CULLING -> culling.leafCullingMode != LeafCullingMode.OFF;
            case HYPIXEL_ARMOR_STAND_FAST_PATH -> hypixel.armorStandHologramFastPath;
            case HYPIXEL_HOLOGRAM_TEXT_CACHE -> hypixel.hologramGlyphLayoutCache;
            case IMMEDIATE_MODE_BATCHING -> render.immediateModeBatching;
            case GUI_TEXT_AND_FONT_CACHE -> render.guiTextAndFontCache;
            case STATIC_BLOCK_ENTITY_FAST_PATH -> render.staticBlockEntityFastPath;
            case ENTITY_SHADOW_AND_LIGHT_FAST_PATH -> render.entityShadowFastPath;
            case IRIS_SHADOW_PASS_CULLING -> render.irisShadowPassCulling;
            case IRIS_REVERSED_Z_SHADOW_FIX -> render.irisReversedZShadowFix;
            case PHOTON_SHADER_OPTIMIZER -> render.photonShaderOptimizer;
            case HOPPER_INVENTORY_CACHING -> server.hopperInventoryCaching;
            case RANDOM_TICK_SECTION_BITMASKS -> server.randomTickSectionBitmasks;
            case POI_LOOKUP_CACHE -> server.poiLookupCache;
            case CHUNK_SLICE_COLLISION_BROADPHASE -> server.chunkSliceCollisionBroadPhase;
            case ASYNC_CHUNK_REGION_IO -> server.asyncChunkRegionIo;
            case FAST_NETWORK_VARINT -> server.fastNetworkVarInt;
        };
    }

    public void sanitize() {
        if (general == null) general = new GeneralSettings();
        if (tick == null) tick = new TickSettings();
        if (memory == null) memory = new MemorySettings();
        if (culling == null) culling = new CullingSettings();
        if (hypixel == null) hypixel = new HypixelSettings();
        if (render == null) render = new RenderSettings();
        if (server == null) server = new ServerSettings();

        if (general.preset == null) general.preset = PerformancePreset.AUTO;
        if (general.liveToggleKey == null) general.liveToggleKey = QuickToggleKey.F9;
        if (culling.leafCullingMode == null) culling.leafCullingMode = LeafCullingMode.CHECKERED;

        schemaVersion = CURRENT_SCHEMA_VERSION;
        tick.unfocusedFpsLimit = clamp(tick.unfocusedFpsLimit, 5, 60);
        tick.minimizedFpsLimit = clamp(tick.minimizedFpsLimit, 1, Math.min(30, tick.unfocusedFpsLimit));
        tick.workerThreadCap = clamp(tick.workerThreadCap, 0, 16);

        culling.occlusionTraceDistance = clamp(culling.occlusionTraceDistance, 32, 256);
        culling.closeSafetyRadius = clamp(culling.closeSafetyRadius, 2, 16);

        hypixel.hologramCacheMaxEntries = clamp(hypixel.hologramCacheMaxEntries, 128, 4096);
        render.irisShadowTinyEntityDistance = clamp(render.irisShadowTinyEntityDistance, 16, 128);
        render.irisShadowBlockEntityDistance = clamp(render.irisShadowBlockEntityDistance, 24, 192);
        server.serverIoThreads = clamp(server.serverIoThreads, 0, 8);
    }

    public LudicrousConfig copy() {
        LudicrousConfig copy = new LudicrousConfig();
        copy.schemaVersion = this.schemaVersion;
        copy.general = this.general.copy();
        copy.tick = this.tick.copy();
        copy.memory = this.memory.copy();
        copy.culling = this.culling.copy();
        copy.hypixel = this.hypixel.copy();
        copy.render = this.render.copy();
        copy.server = this.server.copy();
        return copy;
    }

    public static LudicrousConfig load(Path configFile, PerformancePreset autoRecommended) {
        Objects.requireNonNull(configFile, "configFile");
        if (!Files.exists(configFile)) {
            LudicrousConfig fresh = createForPreset(PerformancePreset.AUTO, autoRecommended);
            fresh.save(configFile);
            return fresh;
        }

        try (Reader reader = Files.newBufferedReader(configFile, StandardCharsets.UTF_8)) {
            LudicrousConfig loaded = GSON.fromJson(reader, LudicrousConfig.class);
            if (loaded == null) {
                LudicrousConfig fresh = createForPreset(PerformancePreset.AUTO, autoRecommended);
                fresh.save(configFile);
                return fresh;
            }
            int loadedSchema = loaded.schemaVersion;
            loaded.sanitize();
            if (loadedSchema < CURRENT_SCHEMA_VERSION) {
                LudicrousConfig template = createForPreset(
                    loaded.general.preset == PerformancePreset.CUSTOM ? PerformancePreset.BALANCED : loaded.general.preset,
                    autoRecommended
                );
                if (loadedSchema < 2) {
                    loaded.tick.environmentBiomeCache = template.tick.environmentBiomeCache;
                    loaded.memory.fastLightEngine = template.memory.fastLightEngine;
                    loaded.memory.fastWorldgenNoise = template.memory.fastWorldgenNoise;
                    loaded.culling.frustumCullBlockEntities = template.culling.frustumCullBlockEntities;
                    loaded.render.guiTextAndFontCache = template.render.guiTextAndFontCache;
                    loaded.render.entityShadowFastPath = template.render.entityShadowFastPath;
                    loaded.server.fastNetworkVarInt = template.server.fastNetworkVarInt;
                }
                if (loadedSchema < 3) {
                    loaded.render.irisShadowTinyEntityDistance = template.render.irisShadowTinyEntityDistance;
                    loaded.render.irisShadowBlockEntityDistance = template.render.irisShadowBlockEntityDistance;
                    loaded.render.photonShaderOptimizer = template.render.photonShaderOptimizer;
                    loaded.render.photonTurboMode = template.render.photonTurboMode;
                }
                loaded.save(configFile);
            } else if (loaded.general.preset != PerformancePreset.CUSTOM) {
                loaded.syncPresetAfterManualEdit(autoRecommended);
            }
            return loaded;
        } catch (IOException | JsonParseException e) {
            LudicrousConstants.LOGGER.warn(
                "Failed to read {} ({}); falling back to hardware-recommended defaults.",
                configFile, e.getMessage()
            );
            LudicrousConfig fresh = createForPreset(PerformancePreset.AUTO, autoRecommended);
            fresh.save(configFile);
            return fresh;
        }
    }

    public synchronized void save(Path configFile) {
        Objects.requireNonNull(configFile, "configFile");
        sanitize();
        Path tmp = null;
        try {
            Path parent = configFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            tmp = parent != null
                ? Files.createTempFile(parent, "ludicrous-", ".json.tmp")
                : Files.createTempFile("ludicrous-", ".json.tmp");
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(this, writer);
            }
            try {
                Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tmp, configFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            if (tmp != null) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException ignored) {
                }
            }
            LudicrousConstants.LOGGER.error("Failed to save Ludicrous config to {}", configFile, e);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
