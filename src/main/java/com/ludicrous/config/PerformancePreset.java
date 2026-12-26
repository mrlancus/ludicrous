package com.ludicrous.config;

import java.util.List;

/**
 * Curated performance presets tailored to real-world hardware and playstyles.
 * Every preset preserves 100% vanilla gameplay parity and 100% Hypixel Watchdog safety.
 */
public enum PerformancePreset {
    AUTO(
        "auto",
        "Auto (Hardware Detected)",
        "Automatically picks the ideal preset for your CPU, OS, RAM, and installed mods.",
        "On Intel MacBooks this selects Intel Mac / Low-End; with Skyblock mods it selects Hypixel; on high-core shader rigs it selects Desktop."
    ),
    POTATO_MAC(
        "potato_mac",
        "Intel Mac / Low-End Laptop",
        "Max FPS, fillrate relief, and cool/quiet thermals for Intel Macs and thin laptops.",
        "Caps unfocused FPS to 15 (1 FPS minimized), bounds worker threads to avoid thermal throttling, and enables full culling + hologram + memory optimizations."
    ),
    BALANCED(
        "balanced",
        "Balanced Vanilla+",
        "All-around smooth performance for everyday Singleplayer and Multiplayer.",
        "Enables safe culling with generous safety radii, checkered leaf culling, memory/math fast paths, and 30 FPS unfocused throttling."
    ),
    HYPIXEL(
        "hypixel",
        "Hypixel Skyblock / Crowded MP",
        "Tuned for crowded lobbies, dungeons, and islands with hundreds of entities & holograms.",
        "Maximizes invisible armor-stand fast paths, hologram glyph caching, entity/particle culling with Skyblock safety exemptions, and HUD/text batching."
    ),
    DESKTOP(
        "desktop",
        "Desktop / Shaders & Voxy",
        "Tuned for high-core desktops running Sodium + Iris shaders + Voxy LODs.",
        "Higher worker thread allowance, Iris shadow-pass culling & 26.2 reversed-Z fix, lighter foreground leaf culling, and full singleplayer/server chunk I/O."
    ),
    ULTRA_SAFE(
        "ultra_safe",
        "Minimal / Diagnostics",
        "Zero-visual-change baseline for troubleshooting or A/B benchmarking.",
        "Keeps only memory deduplication, vanilla-parity math, lightmap caching, and background FPS throttling; all visual culling is turned off."
    ),
    CUSTOM(
        "custom",
        "Custom",
        "Manually customized settings.",
        "Automatically active whenever you tailor individual options beyond a built-in preset."
    );

    private static final List<PerformancePreset> SELECTABLE_PRESETS = List.of(
        AUTO, POTATO_MAC, BALANCED, HYPIXEL, DESKTOP, ULTRA_SAFE
    );

    private final String id;
    private final String displayName;
    private final String tagline;
    private final String description;

    PerformancePreset(String id, String displayName, String tagline, String description) {
        this.id = id;
        this.displayName = displayName;
        this.tagline = tagline;
        this.description = description;
    }

    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public String tagline() {
        return tagline;
    }

    public String description() {
        return description;
    }

    public boolean isSelectableTemplate() {
        return this != CUSTOM;
    }

    public static List<PerformancePreset> selectablePresets() {
        return SELECTABLE_PRESETS;
    }

    public PerformancePreset nextSelectable() {
        int idx = SELECTABLE_PRESETS.indexOf(this);
        if (idx < 0) {
            return AUTO;
        }
        return SELECTABLE_PRESETS.get((idx + 1) % SELECTABLE_PRESETS.size());
    }
}
