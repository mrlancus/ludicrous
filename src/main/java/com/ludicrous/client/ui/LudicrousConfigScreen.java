package com.ludicrous.client.ui;

import com.ludicrous.bootstrap.CompatMatrix;
import com.ludicrous.bootstrap.HardwareProfile;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.bootstrap.ModuleRuntimeState;
import com.ludicrous.bootstrap.OptimizationModule;
import com.ludicrous.client.LudicrousClient;
import com.ludicrous.config.LeafCullingMode;
import com.ludicrous.config.LudicrousConfig;
import com.ludicrous.config.PerformancePreset;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

/**
 * Native Minecraft 26.2 configuration and live-status dashboard for Ludicrous.
 * Built entirely with vanilla widgets (zero external UI library dependencies) and exposed
 * seamlessly through Mod Menu when installed.
 */
public final class LudicrousConfigScreen extends Screen {
    private enum Tab {
        OVERVIEW("Overview"),
        GENERAL("General"),
        TICK("Tick"),
        MEMORY("Memory"),
        CULLING("Culling"),
        RENDER_SERVER("Render");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private final Screen parent;
    private final LudicrousConfig workingConfig;
    private Tab activeTab = Tab.OVERVIEW;
    private LudicrousConfigList listWidget;
    private Button presetCycleButton;
    private Button copyDiagnosticsButton;
    private long copiedFeedbackUntilMs = 0L;

    public LudicrousConfigScreen(Screen parent) {
        super(Component.translatable("screen.ludicrous.title"));
        this.parent = parent;
        LudicrousClient.refreshBlaze3dGraphicsInfo();
        this.workingConfig = LudicrousBootstrap.config().copy();
    }

    @Override
    protected void init() {
        this.clearWidgets();

        HardwareProfile hw = LudicrousBootstrap.hardwareProfile();
        PerformancePreset effective = workingConfig.effectivePreset(hw.recommendedPreset());

        // --- Row 1: Preset selector + Reset to Preset ---
        int presetBarY = 30;
        int totalPresetW = Math.min(440, this.width - 24);
        int presetLeft = (this.width - totalPresetW) / 2;
        int resetW = 112;
        int presetBtnW = totalPresetW - resetW - 6;

        this.presetCycleButton = Button.builder(
            Component.literal("Preset: " + formatPresetLabel(workingConfig.general.preset, effective)),
            btn -> {
                PerformancePreset next = workingConfig.general.preset == PerformancePreset.CUSTOM
                    ? PerformancePreset.AUTO
                    : workingConfig.general.preset.nextSelectable();
                workingConfig.applyPreset(next, hw.recommendedPreset());
                rebuildUiPreservingScroll(false);
            }
        )
            .bounds(presetLeft, presetBarY, presetBtnW, 20)
            .tooltip(Tooltip.create(Component.literal(
                workingConfig.general.preset.tagline() + "\n\n" + workingConfig.general.preset.description()
                    + "\n\nClick to cycle presets: Auto, Intel Mac, Balanced, Hypixel, Desktop, Minimal."
            )))
            .build();
        this.addRenderableWidget(this.presetCycleButton);

        Button resetPresetBtn = Button.builder(
            Component.translatable("screen.ludicrous.apply_preset"),
            btn -> {
                PerformancePreset target = workingConfig.general.preset == PerformancePreset.CUSTOM
                    ? PerformancePreset.AUTO
                    : workingConfig.general.preset;
                workingConfig.applyPreset(target, hw.recommendedPreset());
                rebuildUiPreservingScroll(false);
            }
        )
            .bounds(presetLeft + presetBtnW + 6, presetBarY, resetW, 20)
            .tooltip(Tooltip.create(Component.literal(
                "Re-applies all recommended values for the active preset (or Auto if currently Custom)."
            )))
            .build();
        this.addRenderableWidget(resetPresetBtn);

        // --- Row 2: Category Tabs (compact labels so narrow 320px GUI scales never overflow, Audit M8) ---
        int tabY = 56;
        Tab[] tabs = Tab.values();
        int gap = 3;
        int tabBarW = Math.min(520, this.width - 16);
        int tabW = Math.max(48, (tabBarW - gap * (tabs.length - 1)) / tabs.length);
        int actualTabsW = tabW * tabs.length + gap * (tabs.length - 1);
        int tabStartX = (this.width - actualTabsW) / 2;

        for (int i = 0; i < tabs.length; i++) {
            Tab tab = tabs[i];
            boolean selected = tab == activeTab;
            String label = selected ? "[" + tab.label + "]" : tab.label;
            Button tabBtn = Button.builder(
                Component.literal(label),
                btn -> {
                    if (this.activeTab != tab) {
                        this.activeTab = tab;
                        rebuildUiPreservingScroll(false);
                    }
                }
            )
                .bounds(tabStartX + i * (tabW + gap), tabY, tabW, 20)
                .build();
            tabBtn.active = !selected;
            this.addRenderableWidget(tabBtn);
        }

        // --- Scrollable Main Content ---
        int listTop = 82;
        int footerHeight = 36;
        int listHeight = Math.max(80, this.height - listTop - footerHeight);
        this.listWidget = new LudicrousConfigList(this.minecraft, this.width, listHeight, listTop);
        populateActiveTab();
        this.addRenderableWidget(this.listWidget);

        // --- Footer Bar ---
        int footerY = this.height - 28;
        int footerTotalW = Math.min(440, this.width - 24);
        int footerLeft = (this.width - footerTotalW) / 2;
        int btnGap = 6;
        int diagW = 136;
        int cancelW = 100;
        int saveW = footerTotalW - diagW - cancelW - btnGap * 2;

        boolean showCopied = System.currentTimeMillis() < copiedFeedbackUntilMs;
        this.copyDiagnosticsButton = Button.builder(
            showCopied ? Component.literal("Copied Diagnostics!") : Component.translatable("screen.ludicrous.copy_diagnostics"),
            btn -> {
                if (this.minecraft != null) {
                    this.minecraft.keyboardHandler.setClipboard(LudicrousBootstrap.buildDiagnosticsReport());
                    this.copiedFeedbackUntilMs = System.currentTimeMillis() + 2500L;
                    btn.setMessage(Component.literal("Copied Diagnostics!"));
                }
            }
        )
            .bounds(footerLeft, footerY, diagW, 20)
            .tooltip(Tooltip.create(Component.literal(
                "Copies your hardware profile, active preset, companion mods, auto-yielded modules, and live counters to clipboard."
            )))
            .build();
        this.addRenderableWidget(this.copyDiagnosticsButton);

        Button cancelBtn = Button.builder(
            Component.translatable("screen.ludicrous.cancel"),
            btn -> onClose()
        )
            .bounds(footerLeft + diagW + btnGap, footerY, cancelW, 20)
            .build();
        this.addRenderableWidget(cancelBtn);

        Button saveBtn = Button.builder(
            Component.translatable("screen.ludicrous.done"),
            btn -> {
                LudicrousConfig previous = LudicrousBootstrap.config();
                boolean needsChunkReload = LudicrousBootstrap.isMasterEnabled() != this.workingConfig.general.masterEnabled
                    || previous.culling.leafCullingMode != this.workingConfig.culling.leafCullingMode;
                LudicrousBootstrap.saveUpdatedConfig(this.workingConfig);
                // Always clear client caches on save so culling/text/range edits take effect immediately (Audit M7)
                LudicrousClient.clearAllClientCaches();
                if (needsChunkReload) {
                    LudicrousClient.reloadWorldChunksIfLoaded();
                }
                onClose();
            }
        )
            .bounds(footerLeft + diagW + btnGap + cancelW + btnGap, footerY, saveW, 20)
            .tooltip(Tooltip.create(Component.literal(
                "Saves settings to config/ludicrous.json. Visual, HUD, culling & engine toggles apply immediately (auto-reloads chunks if leaf culling changed)."
            )))
            .build();
        this.addRenderableWidget(saveBtn);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (this.copyDiagnosticsButton != null
            && copiedFeedbackUntilMs > 0L
            && System.currentTimeMillis() >= copiedFeedbackUntilMs) {
            copiedFeedbackUntilMs = 0L;
            this.copyDiagnosticsButton.setMessage(Component.translatable("screen.ludicrous.copy_diagnostics"));
        }

        HardwareProfile hw = LudicrousBootstrap.hardwareProfile();
        PerformancePreset effective = workingConfig.effectivePreset(hw.recommendedPreset());

        graphics.centeredText(this.font, this.title, this.width / 2, 7, 0xFFFFFFFF);
        String subtitle = "%s  •  Effective: %s  •  100%% Vanilla Parity & Watchdog Safe".formatted(
            hw.platformLabel(),
            effective.displayName()
        );
        graphics.centeredText(this.font, subtitle, this.width / 2, 18, 0xFF7BE8DC);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(this.parent);
        }
    }

    private void populateActiveTab() {
        switch (activeTab) {
            case OVERVIEW -> populateOverviewTab();
            case GENERAL -> populateGeneralTab();
            case TICK -> populateTickTab();
            case MEMORY -> populateMemoryTab();
            case CULLING -> populateCullingTab();
            case RENDER_SERVER -> populateRenderAndServerTab();
        }
    }

    private void populateOverviewTab() {
        HardwareProfile hw = LudicrousBootstrap.hardwareProfile();
        CompatMatrix.CompatReport compat = LudicrousBootstrap.compatReport();
        PerformancePreset effective = workingConfig.effectivePreset(hw.recommendedPreset());
        LudicrousRuntimeMetrics.Snapshot metrics = LudicrousBootstrap.metrics().snapshot();

        listWidget.addSectionHeader(
            "What Ludicrous Is Doing Right Now",
            "Live hardware detection, active preset summary, and module safety status"
        );

        addBooleanSettingRow(
            "Ludicrous Master Switch",
            "Quickly toggle all optimizations ON or OFF for instant before/after FPS comparison.",
            workingConfig.general.masterEnabled ? "ENABLED" : "PAUSED",
            workingConfig.general.masterEnabled ? 0xFF55FF88 : 0xFFFF6666,
            "Global kill switch for all Ludicrous optimization modules. Great for A/B benchmarking.",
            () -> workingConfig.general.masterEnabled,
            val -> workingConfig.general.masterEnabled = val,
            false
        );

        listWidget.addInfoCard(
            "Detected Hardware: " + hw.platformLabel(),
            hw.cpuCores() + " CPU threads  •  " + hw.maxHeapMb() + " MB max heap  •  " + hw.recommendationReason(),
            hw.isIntelMac() ? "INTEL MAC" : "DETECTED",
            0xFF55D6FF
        );

        listWidget.addInfoCard(
            "Blaze3D Graphics Backend: " + hw.graphicsBackend(),
            "GPU: " + hw.gpuName() + "  •  Zero raw OpenGL calls (OpenGL 4.1 / MoltenVK / Vulkan safe)",
            "BLAZE3D",
            0xFF66F2E0
        );

        listWidget.addInfoCard(
            "Active Preset: " + formatPresetLabel(workingConfig.general.preset, effective),
            effective.tagline() + "  •  Worker Budget: " + effectiveWorkerThreadsPreview() + " threads",
            workingConfig.general.preset == PerformancePreset.CUSTOM ? "CUSTOM" : "PRESET",
            0xFF88EE88
        );

        int activeCount = 0;
        int upcomingCount = 0;
        int yieldedCount = 0;
        int disabledCount = 0;
        for (OptimizationModule mod : OptimizationModule.values()) {
            ModuleRuntimeState state = evaluateWorkingModuleState(mod);
            switch (state) {
                case ACTIVE -> activeCount++;
                case CONFIGURED_UPCOMING -> upcomingCount++;
                case YIELDED_TO_MOD -> yieldedCount++;
                case DISABLED_BY_USER, INACTIVE_WRONG_SIDE -> disabledCount++;
            }
        }

        listWidget.addInfoCard(
            "Live Tick, Biome & Memory Telemetry (" + metrics.throttleState().label() + ")",
            "LM-Skip: " + metrics.skippedLightmapUpdates()
                + " (" + String.format("%.0f%%", metrics.lightmapSkipPercent()) + ")  •  "
                + "Biome-Skip: " + metrics.biomeSamplesSkipped()
                + "  •  Light-Fast: " + metrics.lightEngineFastPaths()
                + "  •  Dedup: " + metrics.deduplicatedBlockStateObjects(),
            "M1-M6 LIVE",
            0xFF55FF88
        );

        listWidget.addInfoCard(
            "Live Culling, HUD, Scoreboard & Hypixel Telemetry",
            "Culled E:" + metrics.culledEntities()
                + " BE:" + metrics.totalCulledBlockEntities()
                + " P:" + metrics.culledParticles()
                + "  •  Txt/HUD:" + metrics.totalCachedTextDraws()
                + "  •  SB:" + metrics.scoreboardCacheHits()
                + "  •  Stand:" + metrics.armorStandFastPaths(),
            "M3-M6 LIVE",
            0xFF55FF88
        );

        int previewIoBase = workingConfig.server.serverIoThreads > 0
            ? workingConfig.server.serverIoThreads
            : hw.recommendedServerIoThreads();
        int previewIoMax = com.ludicrous.server.io.BoundedIoExecutorFactory.computeMaxIoThreads(previewIoBase);
        listWidget.addInfoCard(
            "Singleplayer & Server Engine Telemetry",
            "Idle Hopper Skips: " + metrics.skippedIdleHopperTicks()
                + "  •  Random-Tick Skips: " + metrics.skippedEmptyRandomTickSections()
                + "  •  Disk I/O Pool: max " + previewIoMax + " threads",
            "M5-M7 LIVE",
            0xFF55FF88
        );

        if (compat.isIrisLoaded()) {
            String packName = com.ludicrous.client.compat.IrisBridge.activeShaderPackName();
            String packDisplay = (packName == null || packName.isBlank()) ? "Active" : packName;
            listWidget.addInfoCard(
                "Iris Shaders & Photon Optimizer (" + packDisplay + ")",
                "Shadow Culled E:" + metrics.shadowPassCulledEntities()
                    + " BE:" + metrics.shadowPassCulledBlockEntities()
                    + "  •  Rev-Z Fixes: " + metrics.reversedZShadowFixes()
                    + "  •  Photon Patched: " + metrics.photonPatchedShaders(),
                "IRIS LIVE",
                0xFF66F2E0
            );
        }

        listWidget.addInfoCard(
            "Optimization Modules (" + OptimizationModule.values().length + " total)",
            activeCount + " active  •  " + upcomingCount + " upcoming  •  " + yieldedCount + " auto-yielded  •  " + disabledCount + " off",
            activeCount > 0 ? activeCount + " ACTIVE" : "PAUSED",
            activeCount > 0 ? 0xFF55FF88 : 0xFFFF6666
        );

        listWidget.addSectionHeader(
            "Companion Mods & Auto-Compatibility",
            "Ludicrous automatically cooperates with Sodium/Iris/Mod Menu and yields overlapping mixins"
        );

        if (compat.detectedCompanions().isEmpty()) {
            listWidget.addInfoCard(
                "Standalone Mode (No companion mods detected)",
                "Zero extra library mods required. Add Sodium for terrain chunk meshing or Mod Menu for easy access.",
                "ZERO DEPS",
                0xFF55FF88
            );
        } else {
            for (CompatMatrix.CompanionMod companion : compat.detectedCompanions()) {
                listWidget.addInfoCard(
                    companion.displayName() + " (" + companion.modId() + ")",
                    companion.synergyNote(),
                    "SYNERGY",
                    0xFF55FF88
                );
            }
        }

        if (compat.yieldedModules().isEmpty()) {
            listWidget.addInfoCard(
                "No Overlapping Optimization Conflicts",
                "Ludicrous owns every enabled module cleanly with zero mixin collisions.",
                "CLEAN",
                0xFF55FF88
            );
        } else {
            for (Map.Entry<OptimizationModule, List<String>> entry : compat.yieldedModules().entrySet()) {
                String mods = String.join(", ", entry.getValue());
                listWidget.addInfoCard(
                    entry.getKey().displayName(),
                    workingConfig.general.autoCompatYielding
                        ? "Auto-yielded to " + mods + " to prevent duplicate mixin overhead."
                        : "Overlaps with " + mods + " (Auto-Compat Yielding is currently OFF).",
                    workingConfig.general.autoCompatYielding ? "YIELDED" : "OVERLAP",
                    workingConfig.general.autoCompatYielding ? 0xFFFFCC55 : 0xFFFF7755
                );
            }
        }
    }

    private void populateGeneralTab() {
        listWidget.addSectionHeader(
            "General, Compatibility & Observability",
            "Control how Ludicrous behaves globally and what diagnostics it surfaces"
        );

        addBooleanSettingRow(
            "Master Switch",
            "Enables or disables all Ludicrous optimizations globally.",
            workingConfig.general.masterEnabled ? "ON" : "OFF",
            workingConfig.general.masterEnabled ? 0xFF55FF88 : 0xFFFF6666,
            "Turn OFF to quickly compare vanilla/Sodium baseline FPS against Ludicrous without removing the JAR.",
            () -> workingConfig.general.masterEnabled,
            val -> workingConfig.general.masterEnabled = val,
            false
        );

        addBooleanSettingRow(
            "Auto-Compat Mixin Yielding",
            "Automatically yields overlapping mixins when Lithium, FerriteCore, EntityCulling, etc. are installed.",
            workingConfig.general.autoCompatYielding ? "SAFE" : "MANUAL",
            workingConfig.general.autoCompatYielding ? 0xFF55FF88 : 0xFFFFCC55,
            "Recommended ON so friends can drop Ludicrous into any existing modpack with zero mixin crashes.",
            () -> workingConfig.general.autoCompatYielding,
            val -> workingConfig.general.autoCompatYielding = val,
            false
        );

        addBooleanSettingRow(
            "Show F3 Debug Line",
            "Adds a compact [Ludicrous] preset & culling summary line to the F3 debug overlay.",
            "UI",
            0xFF66F2E0,
            "Displays active preset and live culled entity/block-entity/particle counters when F3 is open.",
            () -> workingConfig.general.showF3DebugLine,
            val -> workingConfig.general.showF3DebugLine = val,
            false
        );

        addBooleanSettingRow(
            "Compact Live HUD Overlay",
            "Optional lightweight HUD pill showing active preset and live optimization counters.",
            "UI",
            0xFF66F2E0,
            "Off by default to keep your screen clean; enable to watch real-time culling stats during benchmarks.",
            () -> workingConfig.general.showHudOverlay,
            val -> workingConfig.general.showHudOverlay = val,
            false
        );

        CycleButton<com.ludicrous.config.QuickToggleKey> hotkeyBtn = CycleButton.<com.ludicrous.config.QuickToggleKey>builder(
            key -> Component.literal(key.displayName()),
            () -> workingConfig.general.liveToggleKey
        )
            .withValues(com.ludicrous.config.QuickToggleKey.values())
            .displayOnlyValue()
            .withTooltip(k -> Tooltip.create(Component.literal(
                "In-game hotkey to instantly flip Ludicrous ON/OFF and refresh chunks for live A/B FPS comparison without restarting."
            )))
            .create(0, 0, 96, 20, Component.literal("Live A/B Key"), (button, value) -> {
                workingConfig.general.liveToggleKey = value;
                rebuildUiPreservingScroll(true);
            });
        listWidget.addOptionRow(
            "Live A/B Toggle Hotkey",
            "Press in-game to toggle Ludicrous ON/OFF immediately without restarting (auto-reloads chunks).",
            workingConfig.general.liveToggleKey.isEnabled() ? workingConfig.general.liveToggleKey.displayName() : "OFF",
            0xFF66F2E0,
            hotkeyBtn
        );

        addBooleanSettingRow(
            "Verbose Startup Diagnostics Log",
            "Logs the full hardware, preset, and auto-compat matrix breakdown to latest.log on launch.",
            "LOG",
            0xFFAAB8C5,
            "Useful when collecting Spark benchmarks or sharing setup info on GitHub issues.",
            () -> workingConfig.general.verboseStartupLog,
            val -> workingConfig.general.verboseStartupLog = val,
            false
        );
    }

    private void populateTickTab() {
        HardwareProfile hw = LudicrousBootstrap.hardwareProfile();
        listWidget.addSectionHeader(
            "Client Tick Caching & Thermal Relief (Milestone 1)",
            "Fastest wins for Intel MacBook fans, battery life, and smooth main-thread frame pacing"
        );

        addModuleToggleRow(
            OptimizationModule.LIGHTMAP_CACHING,
            () -> workingConfig.tick.lightmapCaching,
            val -> workingConfig.tick.lightmapCaching = val
        );

        addModuleToggleRow(
            OptimizationModule.IDLE_DEBUG_SKIP,
            () -> workingConfig.tick.skipIdleDebugRenderers,
            val -> workingConfig.tick.skipIdleDebugRenderers = val
        );

        addModuleToggleRow(
            OptimizationModule.BACKGROUND_FPS_THROTTLER,
            () -> workingConfig.tick.backgroundFpsThrottling,
            val -> workingConfig.tick.backgroundFpsThrottling = val
        );

        addIntSliderRow(
            "Unfocused Window FPS Limit",
            "Maximum FPS while Minecraft is visible in the background (not focused).",
            "THERMAL",
            0xFF66F2E0,
            "Lower values (15 FPS on Intel Mac) drastically cut fan noise and heat while tabbed out.",
            5, 60, 5,
            () -> workingConfig.tick.unfocusedFpsLimit,
            val -> {
                workingConfig.tick.unfocusedFpsLimit = val;
                if (workingConfig.tick.minimizedFpsLimit > val) {
                    workingConfig.tick.minimizedFpsLimit = val;
                    rebuildUiPreservingScroll(true);
                }
            },
            v -> Component.literal(v + " FPS")
        );

        addIntSliderRow(
            "Minimized Window FPS Limit",
            "Maximum FPS while Minecraft is minimized to the dock or taskbar.",
            "THERMAL",
            0xFF66F2E0,
            "1 FPS keeps connections alive while dropping GPU/CPU load near idle.",
            1, 30, 1,
            () -> workingConfig.tick.minimizedFpsLimit,
            val -> workingConfig.tick.minimizedFpsLimit = val,
            v -> Component.literal(v + " FPS")
        );

        addModuleToggleRow(
            OptimizationModule.ENVIRONMENT_BIOME_CACHE,
            () -> workingConfig.tick.environmentBiomeCache,
            val -> workingConfig.tick.environmentBiomeCache = val
        );

        addModuleToggleRow(
            OptimizationModule.WORKER_THREAD_GOVERNOR,
            () -> workingConfig.tick.workerThreadGovernor,
            val -> workingConfig.tick.workerThreadGovernor = val
        );

        addIntSliderRow(
            "Background Worker Thread Cap",
            "Bounds async culling/meshing worker threads. 0 = Auto (" + hw.recommendedWorkerThreads() + " for this CPU).",
            "THREADS",
            0xFF55D6FF,
            "Caps background workers on laptops to avoid starving the main render thread or triggering thermal throttling.",
            0, 16, 1,
            () -> workingConfig.tick.workerThreadCap,
            val -> workingConfig.tick.workerThreadCap = val,
            v -> Component.literal(v == 0 ? "Auto (" + hw.recommendedWorkerThreads() + ")" : v + " threads")
        );
    }

    private void populateMemoryTab() {
        listWidget.addSectionHeader(
            "Common Memory, Lighting, Worldgen Noise & Math",
            "Active across Client, Singleplayer, and Dedicated Servers — 100% identical vanilla behavior"
        );

        addModuleToggleRow(
            OptimizationModule.BLOCKSTATE_TABLE_DEDUP,
            () -> workingConfig.memory.blockStateTableDeduplication,
            val -> workingConfig.memory.blockStateTableDeduplication = val
        );

        addModuleToggleRow(
            OptimizationModule.HOT_PATH_ALLOCATION_CUTS,
            () -> workingConfig.memory.hotPathAllocationCuts,
            val -> workingConfig.memory.hotPathAllocationCuts = val
        );

        addModuleToggleRow(
            OptimizationModule.FAST_VOXEL_SHAPE_MATH,
            () -> workingConfig.memory.fastVoxelShapeMath,
            val -> workingConfig.memory.fastVoxelShapeMath = val
        );

        addModuleToggleRow(
            OptimizationModule.COMPACT_TRIG_LOOKUP,
            () -> workingConfig.memory.compactTrigLookup,
            val -> workingConfig.memory.compactTrigLookup = val
        );

        addModuleToggleRow(
            OptimizationModule.FAST_LIGHT_ENGINE,
            () -> workingConfig.memory.fastLightEngine,
            val -> workingConfig.memory.fastLightEngine = val
        );

        addModuleToggleRow(
            OptimizationModule.FAST_WORLDGEN_NOISE,
            () -> workingConfig.memory.fastWorldgenNoise,
            val -> workingConfig.memory.fastWorldgenNoise = val
        );
    }

    private void populateCullingTab() {
        listWidget.addSectionHeader(
            "Async Occlusion, Frustum & Hidden-Face Culling",
            "Purely visual client-side culling — zero gameplay, packet, or Watchdog impact"
        );

        addModuleToggleRow(
            OptimizationModule.ASYNC_OCCLUSION_CULLING,
            () -> workingConfig.culling.asyncOcclusionCulling,
            val -> workingConfig.culling.asyncOcclusionCulling = val
        );

        addIntSliderRow(
            "Occlusion Raytrace Distance",
            "Maximum distance in blocks for off-thread entity & block-entity occlusion raytraces.",
            "RANGE",
            0xFF55D6FF,
            "Lower values save worker CPU on laptops; higher values cull distant bases and mega-builds.",
            32, 256, 16,
            () -> workingConfig.culling.occlusionTraceDistance,
            val -> workingConfig.culling.occlusionTraceDistance = val,
            v -> Component.literal(v + " blocks")
        );

        addIntSliderRow(
            "Close Safety Radius",
            "Entities within this radius around the camera are NEVER occluded.",
            "SAFETY",
            0xFF55FF88,
            "Guarantees nearby mobs, players, and bosses never pop in unexpectedly.",
            2, 16, 1,
            () -> workingConfig.culling.closeSafetyRadius,
            val -> workingConfig.culling.closeSafetyRadius = val,
            v -> Component.literal(v + " blocks")
        );

        addBooleanSettingRow(
            "Exempt Glowing Entities",
            "Always renders glowing entities (spectral arrows, dungeon/Skyblock outlines) through walls.",
            "SAFETY",
            0xFF55FF88,
            "Strongly recommended ON for vanilla parity and Hypixel Skyblock dungeons.",
            () -> workingConfig.culling.exemptGlowingEntities,
            val -> workingConfig.culling.exemptGlowingEntities = val,
            true
        );

        addModuleToggleRow(
            OptimizationModule.BLOCK_ENTITY_FRUSTUM_CULLING,
            () -> workingConfig.culling.frustumCullBlockEntities,
            val -> workingConfig.culling.frustumCullBlockEntities = val
        );

        addModuleToggleRow(
            OptimizationModule.BLOCK_ENTITY_CULLING,
            () -> workingConfig.culling.cullBlockEntities,
            val -> workingConfig.culling.cullBlockEntities = val
        );

        addModuleToggleRow(
            OptimizationModule.PARTICLE_CULLING,
            () -> workingConfig.culling.cullParticles,
            val -> workingConfig.culling.cullParticles = val
        );

        addModuleToggleRow(
            OptimizationModule.SIGN_BACKFACE_CULLING,
            () -> workingConfig.culling.cullSignBackfaces,
            val -> workingConfig.culling.cullSignBackfaces = val
        );

        addModuleToggleRow(
            OptimizationModule.ITEM_FRAME_BACKFACE_CULLING,
            () -> workingConfig.culling.cullItemFrameBackfaces,
            val -> workingConfig.culling.cullItemFrameBackfaces = val
        );

        // Leaf culling mode cycler
        ModuleRuntimeState leafState = evaluateWorkingModuleState(OptimizationModule.LEAF_FACE_CULLING);
        CycleButton<LeafCullingMode> leafBtn = CycleButton.<LeafCullingMode>builder(
            mode -> Component.literal(mode.displayName()),
            () -> workingConfig.culling.leafCullingMode
        )
            .withValues(LeafCullingMode.values())
            .displayOnlyValue()
            .withTooltip(mode -> Tooltip.create(Component.literal(
                mode.displayName() + "\n" + mode.description() + "\n\n"
                    + OptimizationModule.LEAF_FACE_CULLING.impactSummary()
            )))
            .create(0, 0, 124, 20, Component.literal("Leaf Culling"), (button, value) -> {
                workingConfig.culling.leafCullingMode = value;
                markManualTuningEdit();
            });
        leafBtn.active = leafState != ModuleRuntimeState.YIELDED_TO_MOD;
        listWidget.addOptionRow(
            OptimizationModule.LEAF_FACE_CULLING.displayName(),
            leafState == ModuleRuntimeState.YIELDED_TO_MOD
                ? LudicrousBootstrap.compatReport().yieldReason(OptimizationModule.LEAF_FACE_CULLING)
                : workingConfig.culling.leafCullingMode.description(),
            formatModuleBadge(OptimizationModule.LEAF_FACE_CULLING, leafState),
            leafState.argbColor(),
            leafBtn
        );

        listWidget.addSectionHeader(
            "Hypixel Skyblock & Crowded Hub Fast Paths",
            "Purpose-built for hubs, dungeons, and islands with hundreds of armor stands & holograms"
        );

        addModuleToggleRow(
            OptimizationModule.HYPIXEL_ARMOR_STAND_FAST_PATH,
            () -> workingConfig.hypixel.armorStandHologramFastPath,
            val -> workingConfig.hypixel.armorStandHologramFastPath = val
        );

        addModuleToggleRow(
            OptimizationModule.HYPIXEL_HOLOGRAM_TEXT_CACHE,
            () -> workingConfig.hypixel.hologramGlyphLayoutCache,
            val -> workingConfig.hypixel.hologramGlyphLayoutCache = val
        );

        addIntSliderRow(
            "Hologram Glyph Cache Size",
            "Maximum cached floating hologram text layouts kept in memory.",
            "CACHE",
            0xFF55D6FF,
            "1024-2048 covers busy Skyblock hubs & islands while using minimal memory.",
            128, 4096, 128,
            () -> workingConfig.hypixel.hologramCacheMaxEntries,
            val -> workingConfig.hypixel.hologramCacheMaxEntries = val,
            v -> Component.literal(v + " entries")
        );

        addBooleanSettingRow(
            "Skyblock Mod Safety Exemptions",
            "Preserves custom entity markers and overlays from Skyblocker, SkyHanni, and Firmament.",
            "WATCHDOG",
            0xFF55FF88,
            "100% Watchdog-safe read-only visual exemptions so QoL markers remain clearly visible.",
            () -> workingConfig.hypixel.skyblockModSafetyExemptions,
            val -> workingConfig.hypixel.skyblockModSafetyExemptions = val,
            true
        );
    }

    private void populateRenderAndServerTab() {
        HardwareProfile hw = LudicrousBootstrap.hardwareProfile();
        listWidget.addSectionHeader(
            "HUD, Scoreboard, Font, Shadows & Block Entities",
            "API-agnostic Blaze3D text/HUD caching, Iris shadow-pass culling & Photon GLSL optimizer"
        );

        addModuleToggleRow(
            OptimizationModule.GUI_TEXT_AND_FONT_CACHE,
            () -> workingConfig.render.guiTextAndFontCache,
            val -> workingConfig.render.guiTextAndFontCache = val
        );

        addModuleToggleRow(
            OptimizationModule.IMMEDIATE_MODE_BATCHING,
            () -> workingConfig.render.immediateModeBatching,
            val -> workingConfig.render.immediateModeBatching = val
        );

        addModuleToggleRow(
            OptimizationModule.ENTITY_SHADOW_AND_LIGHT_FAST_PATH,
            () -> workingConfig.render.entityShadowFastPath,
            val -> workingConfig.render.entityShadowFastPath = val
        );

        addModuleToggleRow(
            OptimizationModule.STATIC_BLOCK_ENTITY_FAST_PATH,
            () -> workingConfig.render.staticBlockEntityFastPath,
            val -> workingConfig.render.staticBlockEntityFastPath = val
        );

        addModuleToggleRow(
            OptimizationModule.IRIS_SHADOW_PASS_CULLING,
            () -> workingConfig.render.irisShadowPassCulling,
            val -> workingConfig.render.irisShadowPassCulling = val
        );

        addIntSliderRow(
            "Iris Shadow Tiny-Entity Distance",
            "Max distance for tiny items, XP orbs, and arrows in Iris shadow passes.",
            "IRIS",
            0xFF66F2E0,
            "Skips sub-pixel item/XP/arrow shadow rendering past this range while keeping player, mob, and boss shadows intact.",
            16, 128, 8,
            () -> workingConfig.render.irisShadowTinyEntityDistance,
            val -> workingConfig.render.irisShadowTinyEntityDistance = val,
            v -> Component.literal(v + " blocks")
        );

        addIntSliderRow(
            "Iris Shadow Block-Entity Distance",
            "Max distance for distant chests, banners, signs, and skulls in Iris shadow passes.",
            "IRIS",
            0xFF66F2E0,
            "Never culls light-emitting block entities (Photon LPV colored lighting stays 100% intact).",
            24, 192, 8,
            () -> workingConfig.render.irisShadowBlockEntityDistance,
            val -> workingConfig.render.irisShadowBlockEntityDistance = val,
            v -> Component.literal(v + " blocks")
        );

        addModuleToggleRow(
            OptimizationModule.IRIS_REVERSED_Z_SHADOW_FIX,
            () -> workingConfig.render.irisReversedZShadowFix,
            val -> workingConfig.render.irisReversedZShadowFix = val
        );

        addModuleToggleRow(
            OptimizationModule.PHOTON_SHADER_OPTIMIZER,
            () -> workingConfig.render.photonShaderOptimizer,
            val -> workingConfig.render.photonShaderOptimizer = val
        );

        addBooleanSettingRow(
            "Photon Turbo Mode (Experimental)",
            "Caps volumetric fog & ultra PCSS shadow step ceilings (16 steps, TAA-converged). Reload Iris (R) to apply.",
            "TURBO",
            0xFFFFCC55,
            "Optional extra GPU boost for 1440p/4K Photon + Voxy on desktop GPUs. Leave OFF for 100% bit-exact fog/shadow skips only.",
            () -> workingConfig.render.photonTurboMode,
            val -> workingConfig.render.photonTurboMode = val,
            true
        );

        listWidget.addSectionHeader(
            "Singleplayer, Dedicated Server & Networking Engine",
            "Accelerates Singleplayer integrated servers, Dedicated Servers & VarInt serialization"
        );

        addModuleToggleRow(
            OptimizationModule.HOPPER_INVENTORY_CACHING,
            () -> workingConfig.server.hopperInventoryCaching,
            val -> workingConfig.server.hopperInventoryCaching = val
        );

        addModuleToggleRow(
            OptimizationModule.RANDOM_TICK_SECTION_BITMASKS,
            () -> workingConfig.server.randomTickSectionBitmasks,
            val -> workingConfig.server.randomTickSectionBitmasks = val
        );

        addModuleToggleRow(
            OptimizationModule.POI_LOOKUP_CACHE,
            () -> workingConfig.server.poiLookupCache,
            val -> workingConfig.server.poiLookupCache = val
        );

        addModuleToggleRow(
            OptimizationModule.CHUNK_SLICE_COLLISION_BROADPHASE,
            () -> workingConfig.server.chunkSliceCollisionBroadPhase,
            val -> workingConfig.server.chunkSliceCollisionBroadPhase = val
        );

        addModuleToggleRow(
            OptimizationModule.FAST_NETWORK_VARINT,
            () -> workingConfig.server.fastNetworkVarInt,
            val -> workingConfig.server.fastNetworkVarInt = val
        );

        addModuleToggleRow(
            OptimizationModule.ASYNC_CHUNK_REGION_IO,
            () -> workingConfig.server.asyncChunkRegionIo,
            val -> workingConfig.server.asyncChunkRegionIo = val
        );

        addIntSliderRow(
            "Async Server Chunk I/O Threads",
            "Bounded disk I/O worker pool for Singleplayer & Dedicated Servers. 0 = Auto (" + hw.recommendedServerIoThreads() + ").",
            "I/O",
            0xFF55D6FF,
            "Offloads chunk NBT compression and saves without thermal-throttling laptops.",
            0, 8, 1,
            () -> workingConfig.server.serverIoThreads,
            val -> workingConfig.server.serverIoThreads = val,
            v -> Component.literal(v == 0 ? "Auto (" + hw.recommendedServerIoThreads() + ")" : v + " threads")
        );
    }

    private void addModuleToggleRow(
        OptimizationModule module,
        BooleanSupplier getter,
        Consumer<Boolean> setter
    ) {
        ModuleRuntimeState state = evaluateWorkingModuleState(module);
        boolean yielded = state == ModuleRuntimeState.YIELDED_TO_MOD;

        String rowDesc = yielded
            ? LudicrousBootstrap.compatReport().yieldReason(module)
            : module.shortDescription();

        String tooltipBody = module.whatItDoes()
            + "\n\nImpact: " + module.impactSummary()
            + "\nScope: " + module.side().label()
            + (module.requiresRestart() ? "  •  Applies on Restart" : "  •  Applies Live")
            + "\nGuarantee: 100% Vanilla Parity & Hypixel Watchdog Safe"
            + (yielded ? "\n\nNote: " + LudicrousBootstrap.compatReport().yieldReason(module) : "");

        CycleButton<Boolean> toggle = CycleButton.onOffBuilder(getter.getAsBoolean())
            .displayOnlyValue()
            .withTooltip(v -> Tooltip.create(Component.literal(tooltipBody)))
            .create(0, 0, 74, 20, Component.literal(module.displayName()), (btn, value) -> {
                setter.accept(value);
                markManualTuningEdit();
            });
        toggle.active = !yielded;

        listWidget.addOptionRow(
            module.displayName(),
            rowDesc,
            formatModuleBadge(module, state),
            state.argbColor(),
            toggle
        );
    }

    private void addBooleanSettingRow(
        String label,
        String description,
        String badge,
        int badgeColor,
        String tooltipText,
        BooleanSupplier getter,
        Consumer<Boolean> setter,
        boolean affectsPreset
    ) {
        CycleButton<Boolean> toggle = CycleButton.onOffBuilder(getter.getAsBoolean())
            .displayOnlyValue()
            .withTooltip(v -> Tooltip.create(Component.literal(tooltipText)))
            .create(0, 0, 74, 20, Component.literal(label), (btn, value) -> {
                setter.accept(value);
                if (affectsPreset) {
                    markManualTuningEdit();
                } else {
                    rebuildUiPreservingScroll(true);
                }
            });

        listWidget.addOptionRow(label, description, badge, badgeColor, toggle);
    }

    private void addIntSliderRow(
        String label,
        String description,
        String badge,
        int badgeColor,
        String tooltipText,
        int min,
        int max,
        int step,
        IntSupplier getter,
        IntConsumer setter,
        IntFunction<Component> formatter
    ) {
        LudicrousIntSlider slider = new LudicrousIntSlider(
            0, 0, 124, 20,
            min, max, step,
            getter.getAsInt(),
            formatter,
            value -> {
                setter.accept(value);
                HardwareProfile hw = LudicrousBootstrap.hardwareProfile();
                workingConfig.syncPresetAfterManualEdit(hw.recommendedPreset());
                // Keep top Preset button label synchronized live on slider edits (Audit M8)
                if (this.presetCycleButton != null) {
                    PerformancePreset eff = workingConfig.effectivePreset(hw.recommendedPreset());
                    this.presetCycleButton.setMessage(Component.literal("Preset: " + formatPresetLabel(workingConfig.general.preset, eff)));
                }
            }
        );
        slider.setTooltip(Tooltip.create(Component.literal(tooltipText)));
        listWidget.addOptionRow(label, description, badge, badgeColor, slider);
    }

    private ModuleRuntimeState evaluateWorkingModuleState(OptimizationModule module) {
        if (workingConfig.general.autoCompatYielding && LudicrousBootstrap.compatReport().isYielded(module)) {
            return ModuleRuntimeState.YIELDED_TO_MOD;
        }
        if (!workingConfig.isModuleEnabled(module)) {
            return ModuleRuntimeState.DISABLED_BY_USER;
        }
        return module.isImplemented()
            ? ModuleRuntimeState.ACTIVE
            : ModuleRuntimeState.CONFIGURED_UPCOMING;
    }

    private static String formatModuleBadge(OptimizationModule module, ModuleRuntimeState state) {
        if (state == ModuleRuntimeState.CONFIGURED_UPCOMING) {
            return "SOON";
        }
        if (state == ModuleRuntimeState.ACTIVE && module.requiresRestart()) {
            return "STARTUP";
        }
        return state.badge();
    }

    private static String formatPresetLabel(PerformancePreset selected, PerformancePreset effective) {
        if (selected == PerformancePreset.AUTO) {
            return "Auto (" + effective.displayName() + ")";
        }
        return selected.displayName();
    }

    private int effectiveWorkerThreadsPreview() {
        int cap = workingConfig.tick.workerThreadCap;
        return cap > 0 ? cap : LudicrousBootstrap.hardwareProfile().recommendedWorkerThreads();
    }

    private void markManualTuningEdit() {
        workingConfig.syncPresetAfterManualEdit(LudicrousBootstrap.hardwareProfile().recommendedPreset());
        rebuildUiPreservingScroll(true);
    }

    private void rebuildUiPreservingScroll(boolean preserveScroll) {
        double scroll = (preserveScroll && this.listWidget != null) ? this.listWidget.scrollAmount() : 0.0;
        this.init();
        if (preserveScroll && this.listWidget != null) {
            this.listWidget.setScrollAmount(scroll);
        }
    }
}
