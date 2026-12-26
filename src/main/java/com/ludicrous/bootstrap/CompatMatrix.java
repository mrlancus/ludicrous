package com.ludicrous.bootstrap;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Declarative auto-compatibility matrix consulted by {@link LudicrousMixinPlugin}
 * before mixins apply. Prevents mixin conflicts with popular optimization and companion mods.
 */
public final class CompatMatrix {
    public record CompanionMod(String modId, String displayName, String synergyNote) {
    }

    public record YieldRule(List<String> modIds, String displayName, List<OptimizationModule> yieldedModules) {
    }

    public static final class CompatReport {
        private final List<CompanionMod> detectedCompanions;
        private final Map<OptimizationModule, List<String>> yieldedModules;

        public CompatReport(List<CompanionMod> detectedCompanions, Map<OptimizationModule, List<String>> yieldedModules) {
            this.detectedCompanions = List.copyOf(detectedCompanions);
            Map<OptimizationModule, List<String>> immutableYields = new EnumMap<>(OptimizationModule.class);
            for (var entry : yieldedModules.entrySet()) {
                immutableYields.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            this.yieldedModules = Collections.unmodifiableMap(immutableYields);
        }

        public List<CompanionMod> detectedCompanions() {
            return detectedCompanions;
        }

        public Map<OptimizationModule, List<String>> yieldedModules() {
            return yieldedModules;
        }

        public boolean isYielded(OptimizationModule module) {
            return yieldedModules.containsKey(module);
        }

        public List<String> yieldedTo(OptimizationModule module) {
            return yieldedModules.getOrDefault(module, List.of());
        }

        public String yieldReason(OptimizationModule module) {
            List<String> mods = yieldedTo(module);
            if (mods.isEmpty()) {
                return "";
            }
            return "Auto-yielded to " + String.join(", ", mods);
        }

        public String companionsSummary() {
            if (detectedCompanions.isEmpty()) {
                return "Standalone (no companion mods detected)";
            }
            return detectedCompanions.stream()
                .map(CompanionMod::displayName)
                .reduce((a, b) -> a + ", " + b)
                .orElse("None");
        }
    }

    private static final List<CompanionMod> KNOWN_COMPANIONS = List.of(
        new CompanionMod("sodium", "Sodium", "Full synergy — Sodium handles terrain meshing; Ludicrous targets entities, memory & tick."),
        new CompanionMod("iris", "Iris Shaders", "Shader-aware synergy — enables Iris shadow-pass culling & 26.2 reversed-Z fix hooks."),
        new CompanionMod("voxy", "Voxy", "LOD-safe synergy — leaves Voxy far-plane & LOD passes untouched."),
        new CompanionMod("distanthorizons", "Distant Horizons", "LOD-safe synergy — leaves LOD depth passes untouched."),
        new CompanionMod("modmenu", "Mod Menu", "In-game Ludicrous Settings screen exposed via Mod Menu."),
        new CompanionMod("fabric-api", "Fabric API", "Optional integration available (not required for core optimizations)."),
        new CompanionMod("skyblocker", "Skyblocker", "Skyblock safety exemptions active for custom markers & overlays."),
        new CompanionMod("skyhanni", "SkyHanni", "Skyblock safety exemptions active for custom markers & overlays."),
        new CompanionMod("firmament", "Firmament", "Skyblock safety exemptions active for custom markers & overlays."),
        new CompanionMod("rei", "REI", "Preserves custom GUI & overlay rendering hooks."),
        new CompanionMod("emi", "EMI", "Preserves custom GUI & overlay rendering hooks."),
        new CompanionMod("create", "Create", "Conservative block-entity allowlist active to preserve Flywheel animations."),
        new CompanionMod("flywheel", "Flywheel", "Conservative block-entity allowlist active."),
        new CompanionMod("litematica", "Litematica", "Preserves schematic & overlay render hooks."),
        new CompanionMod("replaymod", "ReplayMod", "Preserves camera & replay capture hooks."),
        new CompanionMod("spark", "Spark", "Profiling companion detected — great for before/after benchmarks.")
    );

    private static final List<YieldRule> YIELD_RULES = List.of(
        new YieldRule(
            List.of("lithium"),
            "Lithium",
            List.of(
                OptimizationModule.FAST_VOXEL_SHAPE_MATH,
                OptimizationModule.COMPACT_TRIG_LOOKUP,
                OptimizationModule.HOPPER_INVENTORY_CACHING,
                OptimizationModule.RANDOM_TICK_SECTION_BITMASKS,
                OptimizationModule.POI_LOOKUP_CACHE,
                OptimizationModule.CHUNK_SLICE_COLLISION_BROADPHASE
            )
        ),
        new YieldRule(
            List.of("ferritecore", "ferrite-core"),
            "FerriteCore",
            List.of(OptimizationModule.BLOCKSTATE_TABLE_DEDUP)
        ),
        new YieldRule(
            List.of("immediatelyfast", "immediately-fast"),
            "ImmediatelyFast",
            List.of(OptimizationModule.IMMEDIATE_MODE_BATCHING)
        ),
        new YieldRule(
            List.of("entityculling", "entity-culling"),
            "EntityCulling",
            List.of(OptimizationModule.ASYNC_OCCLUSION_CULLING, OptimizationModule.BLOCK_ENTITY_CULLING)
        ),
        new YieldRule(
            List.of("moreculling", "more-culling"),
            "MoreCulling",
            List.of(
                OptimizationModule.SIGN_BACKFACE_CULLING,
                OptimizationModule.ITEM_FRAME_BACKFACE_CULLING,
                OptimizationModule.LEAF_FACE_CULLING
            )
        ),
        new YieldRule(
            List.of("badoptimizations"),
            "BadOptimizations",
            List.of(OptimizationModule.LIGHTMAP_CACHING, OptimizationModule.IDLE_DEBUG_SKIP)
        ),
        new YieldRule(
            List.of("dynamic_fps", "dynamicfps"),
            "Dynamic FPS",
            List.of(OptimizationModule.BACKGROUND_FPS_THROTTLER)
        ),
        new YieldRule(
            List.of("c2me"),
            "C2ME",
            List.of(OptimizationModule.ASYNC_CHUNK_REGION_IO)
        ),
        new YieldRule(
            List.of("particle_core", "particle-core"),
            "Particle Core",
            List.of(OptimizationModule.PARTICLE_CULLING)
        ),
        new YieldRule(
            List.of("enhancedblockentities", "betterblockentities"),
            "Enhanced/Better Block Entities",
            List.of(OptimizationModule.STATIC_BLOCK_ENTITY_FAST_PATH)
        )
    );

    private CompatMatrix() {
    }

    public static CompatReport evaluate(Set<String> loadedModIds) {
        Set<String> mods = loadedModIds == null ? Set.of() : loadedModIds;
        List<CompanionMod> detectedCompanions = new ArrayList<>();
        for (CompanionMod companion : KNOWN_COMPANIONS) {
            if (mods.contains(companion.modId())) {
                detectedCompanions.add(companion);
            }
        }

        Map<OptimizationModule, List<String>> yields = new EnumMap<>(OptimizationModule.class);
        Map<String, Boolean> matchedRuleCache = new LinkedHashMap<>();
        for (YieldRule rule : YIELD_RULES) {
            boolean present = rule.modIds().stream().anyMatch(mods::contains);
            matchedRuleCache.put(rule.displayName(), present);
            if (present) {
                for (OptimizationModule module : rule.yieldedModules()) {
                    yields.computeIfAbsent(module, k -> new ArrayList<>()).add(rule.displayName());
                }
            }
        }

        return new CompatReport(detectedCompanions, yields);
    }
}
