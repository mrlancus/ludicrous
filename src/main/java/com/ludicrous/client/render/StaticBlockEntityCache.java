package com.ludicrous.client.render;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.SkullBlock;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Safe cache and constant helpers for static vanilla block entities (player skulls & closed chests).
 * Keeps short TTL on player skull profiles so async skin downloads resolve promptly while skipping
 * repeated per-frame RenderType lookups in decorative skull clusters and storage halls.
 */
public final class StaticBlockEntityCache {
    public static final Float CLOSED_CHEST_OPENNESS = Float.valueOf(0.0f);
    private static final int MAX_SKULL_ENTRIES = 512;
    private static final long PLAYER_SKIN_TTL_MS = 2000L;

    public record SkullKey(SkullBlock.Type type, ResolvableProfile profile) {
    }

    private record TimedRenderType(RenderType renderType, long expiresAtMs) {
    }

    private static final LinkedHashMap<SkullKey, TimedRenderType> SKULL_RENDER_TYPES =
        new LinkedHashMap<>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<SkullKey, TimedRenderType> eldest) {
                return size() > MAX_SKULL_ENTRIES;
            }
        };

    private StaticBlockEntityCache() {
    }

    public static RenderType getOrResolveSkullRenderType(
        SkullBlock.Type type,
        ResolvableProfile profile,
        Supplier<RenderType> resolver
    ) {
        if (type == null) {
            return resolver.get();
        }
        long now = System.currentTimeMillis();
        SkullKey key = new SkullKey(type, profile);
        TimedRenderType cached = SKULL_RENDER_TYPES.get(key);
        if (cached != null && (cached.expiresAtMs == Long.MAX_VALUE || now < cached.expiresAtMs)) {
            return cached.renderType;
        }
        RenderType resolved = resolver.get();
        if (resolved != null) {
            long expiry = (type == SkullBlock.Types.PLAYER && profile != null)
                ? (now + PLAYER_SKIN_TTL_MS)
                : Long.MAX_VALUE;
            SKULL_RENDER_TYPES.put(key, new TimedRenderType(resolved, expiry));
        }
        return resolved;
    }

    public static void clear() {
        SKULL_RENDER_TYPES.clear();
    }

    public static int skullCacheSize() {
        return SKULL_RENDER_TYPES.size();
    }

    public static boolean sameKey(SkullKey a, SkullKey b) {
        return Objects.equals(a, b);
    }
}
