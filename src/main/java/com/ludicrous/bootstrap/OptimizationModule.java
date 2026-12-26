package com.ludicrous.bootstrap;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Authoritative catalog of every Ludicrous optimization module, its mixin package prefix,
 * side boundary, milestone status, and plain-English explanation for the in-game UI.
 */
public enum OptimizationModule {
    // --- Milestone 1: Zero-Risk Client Tick & Thermal Relief ---
    LIGHTMAP_CACHING(
        "client.tick.lightmap_cache",
        "com.ludicrous.mixin.client.tick.lightmap",
        OptimizationCategory.TICK_THERMAL,
        OptimizationSide.CLIENT,
        1,
        "Dirty-Flag Lightmap Caching",
        "Skips redundant lightmap texture recomputation and GPU re-uploads when lighting inputs are unchanged.",
        "Tracks gamma, skylight flicker, dimension, and status effects so Blaze3D only updates the lightmap when needed.",
        "Lowers main-thread tick & GPU upload overhead every frame."
    ),
    IDLE_DEBUG_SKIP(
        "client.tick.idle_debug_skip",
        "com.ludicrous.mixin.client.tick.debug",
        OptimizationCategory.TICK_THERMAL,
        OptimizationSide.CLIENT,
        1,
        "Idle Debug Renderer Skip",
        "Short-circuits vanilla debug renderer iteration when no debug visualizations are active.",
        "Avoids looping over empty debug render layers during normal gameplay while preserving F3/debug overlays.",
        "Removes wasted per-frame CPU dispatch."
    ),
    BACKGROUND_FPS_THROTTLER(
        "client.tick.background_fps",
        "com.ludicrous.mixin.client.tick.fps",
        OptimizationCategory.TICK_THERMAL,
        OptimizationSide.CLIENT,
        1,
        "Background FPS Throttler",
        "Caps framerate automatically when Minecraft is unfocused or minimized.",
        "Dramatically reduces CPU/GPU power draw, heat, and fan noise on laptops when tabbed out.",
        "Huge thermal & battery relief on Intel MacBooks."
    ),
    WORKER_THREAD_GOVERNOR(
        "client.tick.worker_cap",
        "com.ludicrous.mixin.client.tick.workers",
        OptimizationCategory.TICK_THERMAL,
        OptimizationSide.CLIENT,
        1,
        "Laptop-Safe Worker Thread Cap",
        "Bounds background worker threads on low-core CPUs to prevent thermal spikes and contention.",
        "Prevents background chunk/culling workers from starving the render thread on 4-8 thread laptops.",
        "Smoother 1% lows and cooler sustained temperatures."
    ),

    // --- Milestone 2: Common Memory, GC & Vanilla-Parity Math ---
    BLOCKSTATE_TABLE_DEDUP(
        "common.memory.blockstate_dedup",
        "com.ludicrous.mixin.common.memory.blockstate",
        OptimizationCategory.MEMORY_MATH,
        OptimizationSide.COMMON,
        2,
        "BlockState Table Deduplication",
        "Shares identical immutable BlockState neighbor & property lookup tables.",
        "Eliminates duplicate state lookup arrays in memory without altering any block behavior.",
        "Cuts heap usage by hundreds of MB on both client and server."
    ),
    HOT_PATH_ALLOCATION_CUTS(
        "common.memory.alloc_cuts",
        "com.ludicrous.mixin.common.memory.alloc",
        OptimizationCategory.MEMORY_MATH,
        OptimizationSide.COMMON,
        2,
        "Hot-Path Allocation Cuts",
        "Removes avoidable short-lived object allocations inside render, tick, and world access loops.",
        "Replaces temporary BlockPos/array/stream allocations in profiled hot paths to shrink GC pause spikes.",
        "Cleaner frame pacing and fewer GC stutters."
    ),
    FAST_VOXEL_SHAPE_MATH(
        "common.math.voxel_shape",
        "com.ludicrous.mixin.common.math.voxel",
        OptimizationCategory.MEMORY_MATH,
        OptimizationSide.COMMON,
        2,
        "Fast VoxelShape Math",
        "Short-circuits single-AABB and full-cube VoxelShape collision queries.",
        "Produces bit-for-bit identical collision results to vanilla while skipping general multi-box loops.",
        "Faster entity movement and terrain collision checks."
    ),
    COMPACT_TRIG_LOOKUP(
        "common.math.trig_lookup",
        "com.ludicrous.mixin.common.math.trig",
        OptimizationCategory.MEMORY_MATH,
        OptimizationSide.COMMON,
        2,
        "Compact Trig & Math Fast Paths",
        "Uses compact cache-friendly lookup tables for hot trigonometric math where vanilla parity holds.",
        "Keeps hot sin/cos lookups in L1 cache with strict vanilla-parity tolerance verification.",
        "Small, steady CPU gain across client and server."
    ),

    // --- Milestone 3: Async Occlusion, Overdraw & Hypixel Skyblock ---
    ASYNC_OCCLUSION_CULLING(
        "client.culling.async_occlusion",
        "com.ludicrous.mixin.client.culling.occlusion",
        OptimizationCategory.CULLING,
        OptimizationSide.CLIENT,
        3,
        "Async Entity Occlusion Culling",
        "Raytraces off-thread to skip rendering entities completely hidden behind solid walls.",
        "Runs fast 3D DDA voxel checks on a low-priority worker thread; exempts glowing and nearby entities.",
        "Massive FPS boost in crowded lobbies, towns, and bases."
    ),
    BLOCK_ENTITY_CULLING(
        "client.culling.block_entities",
        "com.ludicrous.mixin.client.culling.blockentity",
        OptimizationCategory.CULLING,
        OptimizationSide.CLIENT,
        3,
        "Block-Entity Occlusion Culling",
        "Skips rendering chests, signs, banners, and skulls hidden behind opaque terrain.",
        "Uses the async occlusion visibility cache so large storage rooms stop tanking FPS from outside.",
        "Huge speedup near chest halls and Skyblock islands."
    ),
    PARTICLE_CULLING(
        "client.culling.particles",
        "com.ludicrous.mixin.client.culling.particle",
        OptimizationCategory.CULLING,
        OptimizationSide.CLIENT,
        3,
        "Particle Frustum & Occlusion Culling",
        "Skips rendering offscreen and wall-occluded particles while keeping client tick logic untouched.",
        "Avoids building vertex quads for particles you cannot see during combat, dungeons, or hubs.",
        "Big 1% low improvement during heavy particle spam."
    ),
    SIGN_BACKFACE_CULLING(
        "client.culling.sign_backfaces",
        "com.ludicrous.mixin.client.culling.sign",
        OptimizationCategory.CULLING,
        OptimizationSide.CLIENT,
        3,
        "Sign Back-Face & Text Culling",
        "Skips rendering the back face and unreadable back text of signs viewed from behind.",
        "Purely visual dot-product check before submitting sign text and back-face geometry.",
        "Eliminates heavy font draw overhead near sign walls."
    ),
    ITEM_FRAME_BACKFACE_CULLING(
        "client.culling.item_frame_backfaces",
        "com.ludicrous.mixin.client.culling.itemframe",
        OptimizationCategory.CULLING,
        OptimizationSide.CLIENT,
        3,
        "Item-Frame & Painting Back Culling",
        "Skips hidden back-faces of wall-mounted item frames and paintings.",
        "Avoids rendering occluded backing geometry when mounted flush against solid blocks.",
        "Reduces draw overhead in decorated storage rooms."
    ),
    LEAF_FACE_CULLING(
        "client.culling.leaf_faces",
        "com.ludicrous.mixin.client.culling.leaf",
        OptimizationCategory.CULLING,
        OptimizationSide.CLIENT,
        3,
        "Interior Leaf-Face Culling",
        "Reduces redundant interior leaf faces according to the selected Leaf Culling Mode.",
        "Cuts fragment overdraw dramatically in dense forests without changing outer tree silhouettes.",
        "Major Intel integrated GPU fillrate relief."
    ),
    HYPIXEL_ARMOR_STAND_FAST_PATH(
        "client.hypixel.armor_stand_fast_path",
        "com.ludicrous.mixin.client.hypixel.armorstand",
        OptimizationCategory.HYPIXEL,
        OptimizationSide.CLIENT,
        3,
        "Invisible Armor-Stand Fast Path",
        "Skips full humanoid limb/pose matrix setup for invisible empty marker armor stands.",
        "Built for Hypixel Skyblock hubs, dungeons, and islands where hundreds of invisible stands act as labels.",
        "Large CPU frame-time drop in crowded Skyblock hubs."
    ),
    HYPIXEL_HOLOGRAM_TEXT_CACHE(
        "client.hypixel.hologram_text_cache",
        "com.ludicrous.mixin.client.hypixel.hologram",
        OptimizationCategory.HYPIXEL,
        OptimizationSide.CLIENT,
        3,
        "Hologram Glyph Layout Cache",
        "Caches prepared font glyph layout data for unchanged floating hologram nametags.",
        "Avoids re-parsing styled text components and glyph positions every frame for static holograms.",
        "Major FPS jump in Skyblock hubs, dungeons, and islands."
    ),

    // --- Milestone 4: Blaze3D Batching, Static BE Fast-Path & Iris Hooks ---
    IMMEDIATE_MODE_BATCHING(
        "client.render.immediate_batching",
        "com.ludicrous.mixin.client.render.batching",
        OptimizationCategory.RENDER_SHADERS,
        OptimizationSide.CLIENT,
        4,
        "Blaze3D Immediate-Mode Batching",
        "Pools and batches immediate-mode HUD, text, map, and entity submissions via Blaze3D.",
        "Zero raw OpenGL calls; compatible with OpenGL 4.1, MoltenVK, and Vulkan backends.",
        "Slashes draw-call CPU overhead in HUD-heavy scenes."
    ),
    STATIC_BLOCK_ENTITY_FAST_PATH(
        "client.render.static_be_fast_path",
        "com.ludicrous.mixin.client.render.blockentity",
        OptimizationCategory.RENDER_SHADERS,
        OptimizationSide.CLIENT,
        4,
        "Static Block-Entity Fast Path",
        "Optimizes unopened vanilla chests, signs, beds, and player skulls while preserving animations.",
        "Automatically falls back to vanilla block-entity rendering whenever animated or modded.",
        "Cuts block-entity render cost in storage halls & hubs."
    ),
    IRIS_SHADOW_PASS_CULLING(
        "client.render.iris_shadow_culling",
        "com.ludicrous.mixin.client.render.iris.shadow",
        OptimizationCategory.RENDER_SHADERS,
        OptimizationSide.CLIENT,
        4,
        "Iris Shadow-Pass Entity Culling",
        "Applies tighter culling for tiny, invisible, or occluded entities during Iris shader shadow passes.",
        "Only active when Iris is installed; leaves main camera pass and shader pack uniforms untouched.",
        "Higher FPS with Iris shaders on desktop GPUs."
    ),
    IRIS_REVERSED_Z_SHADOW_FIX(
        "client.render.iris_reversed_z_fix",
        "com.ludicrous.mixin.client.render.iris.reversedz",
        OptimizationCategory.RENDER_SHADERS,
        OptimizationSide.CLIENT,
        4,
        "Iris 26.2 Reversed-Z Shadow Fix",
        "Normalizes reversed-Z projection matrices for affected Iris 26.2 shadow culling frustums.",
        "Prevents redundant shadow terrain submission on unpatched Iris 26.2 builds with exact visual parity.",
        "Up to 35-40% shadow-pass FPS recovery when affected."
    ),

    // --- Milestone 5: Universal Singleplayer & Dedicated Server Engine ---
    HOPPER_INVENTORY_CACHING(
        "server.tick.hopper_cache",
        "com.ludicrous.mixin.server.tick.hopper",
        OptimizationCategory.SERVER_ENGINE,
        OptimizationSide.SERVER,
        5,
        "Hopper & Inventory State Caching",
        "Tracks inventory mutations to skip scanning idle full or empty hoppers every tick.",
        "100% vanilla item transfer order and timing; dormant on remote multiplayer servers.",
        "Big MSPT drop in redstone storage and farm worlds."
    ),
    RANDOM_TICK_SECTION_BITMASKS(
        "server.tick.random_tick_bitmask",
        "com.ludicrous.mixin.server.tick.randomtick",
        OptimizationCategory.SERVER_ENGINE,
        OptimizationSide.SERVER,
        5,
        "Random-Tick Section Bitmasks",
        "Tracks randomly ticking block counts per chunk section to skip empty/stone sections in O(1).",
        "Preserves exact vanilla random-tick probabilities and RNG sequence.",
        "Lower server & singleplayer tick time across loaded chunks."
    ),
    POI_LOOKUP_CACHE(
        "server.tick.poi_cache",
        "com.ludicrous.mixin.server.tick.poi",
        OptimizationCategory.SERVER_ENGINE,
        OptimizationSide.SERVER,
        5,
        "POI Lookup Caching",
        "Accelerates villager, portal, and bee Point-of-Interest spatial queries.",
        "Invalidates deterministically on any POI block change for exact vanilla parity.",
        "Cuts villager trading hall and portal lookup spikes."
    ),
    CHUNK_SLICE_COLLISION_BROADPHASE(
        "server.tick.collision_broadphase",
        "com.ludicrous.mixin.server.tick.collision",
        OptimizationCategory.SERVER_ENGINE,
        OptimizationSide.SERVER,
        5,
        "Chunk-Slice Collision Broad-Phase",
        "Uses chunk-section spatial slices to skip redundant entity collision scans.",
        "Identical vanilla collision pairs and resolution order.",
        "Reduces MSPT in dense mob/farm areas."
    ),
    ASYNC_CHUNK_REGION_IO(
        "server.io.async_chunk_region",
        "com.ludicrous.mixin.server.io.chunk",
        OptimizationCategory.SERVER_ENGINE,
        OptimizationSide.SERVER,
        5,
        "Bounded Async Chunk Region I/O",
        "Offloads chunk NBT compression and region disk writes to a hardware-governed worker pool.",
        "Keeps laptop CPUs cool while letting high-core desktops stream chunks smoothly during elytra flight.",
        "Eliminates singleplayer/server chunk-save stutters."
    );

    private final String id;
    private final String mixinPackagePrefix;
    private final OptimizationCategory category;
    private final OptimizationSide side;
    private final int milestone;
    private final String displayName;
    private final String shortDescription;
    private final String whatItDoes;
    private final String impactSummary;

    OptimizationModule(
        String id,
        String mixinPackagePrefix,
        OptimizationCategory category,
        OptimizationSide side,
        int milestone,
        String displayName,
        String shortDescription,
        String whatItDoes,
        String impactSummary
    ) {
        this.id = id;
        this.mixinPackagePrefix = mixinPackagePrefix;
        this.category = category;
        this.side = side;
        this.milestone = milestone;
        this.displayName = displayName;
        this.shortDescription = shortDescription;
        this.whatItDoes = whatItDoes;
        this.impactSummary = impactSummary;
    }

    public String id() {
        return id;
    }

    public String mixinPackagePrefix() {
        return mixinPackagePrefix;
    }

    public OptimizationCategory category() {
        return category;
    }

    public OptimizationSide side() {
        return side;
    }

    public int milestone() {
        return milestone;
    }

    public boolean isImplemented() {
        return milestone <= com.ludicrous.LudicrousConstants.CURRENT_MILESTONE;
    }

    public String displayName() {
        return displayName;
    }

    public String shortDescription() {
        return shortDescription;
    }

    public String whatItDoes() {
        return whatItDoes;
    }

    public String impactSummary() {
        return impactSummary;
    }

    public boolean isWatchdogSafe() {
        return true;
    }

    public static List<OptimizationModule> byCategory(OptimizationCategory category) {
        return Arrays.stream(values())
            .filter(m -> m.category == category)
            .toList();
    }

    public static Optional<OptimizationModule> findByMixinClassName(String mixinClassName) {
        for (OptimizationModule module : values()) {
            if (mixinClassName.startsWith(module.mixinPackagePrefix + ".")
                || mixinClassName.equals(module.mixinPackagePrefix)) {
                return Optional.of(module);
            }
        }
        return Optional.empty();
    }
}
