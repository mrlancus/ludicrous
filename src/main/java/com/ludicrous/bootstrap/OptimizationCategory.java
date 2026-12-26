package com.ludicrous.bootstrap;

/**
 * Logical grouping for optimization modules and config UI tabs.
 */
public enum OptimizationCategory {
    GENERAL("General & Diagnostics", "Global controls, presets, HUD, and compatibility behavior"),
    TICK_THERMAL("Tick & Thermal", "Client tick caches, unfocused FPS throttling, and laptop thread caps"),
    MEMORY_MATH("Memory & Math", "Shared BlockState tables, GC allocation cuts, and vanilla-parity math"),
    CULLING("Culling & Overdraw", "Async occlusion culling, hidden faces, leaves, signs, and particles"),
    HYPIXEL("Hypixel & Crowded MP", "Armor-stand/hologram fast paths and floating text glyph caching"),
    RENDER_SHADERS("Render & Shaders", "Blaze3D batching, static block-entity fast paths, and Iris hooks"),
    SERVER_ENGINE("Singleplayer & Server", "Vanilla-parity tick, hopper, POI, collision, and async chunk I/O");

    private final String displayName;
    private final String description;

    OptimizationCategory(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }
}
