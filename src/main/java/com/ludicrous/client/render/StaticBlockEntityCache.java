package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.SkullBlock;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Zero-allocation enum-indexed cache for static vanilla skull {@link RenderType}s and constant
 * closed-chest helpers (Audit H10). Invalidates automatically on resource reload.
 */
public final class StaticBlockEntityCache {
    public static final Float CLOSED_CHEST_OPENNESS = Float.valueOf(0.0f);
    private static final int MAX_SKULL_ENTRIES = 512;
    private static final long PLAYER_SKIN_TTL_MS = 2000L;

    public record SkullKey(SkullBlock.Type type, ResolvableProfile profile) {
    }

    private record TimedRenderType(RenderType renderType, long expiresAtMs) {
    }

    // Zero-allocation fast array for vanilla SkullBlock.Types (skeleton, creeper, zombie, dragon, piglin, default player)
    private static final RenderType[] VANILLA_SKULL_TYPES = new RenderType[SkullBlock.Types.values().length];
    private static int cachedEpoch = -1;

    private static final LinkedHashMap<SkullKey, TimedRenderType> SKULL_RENDER_TYPES =
        new LinkedHashMap<>(128, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<SkullKey, TimedRenderType> eldest) {
                return size() > MAX_SKULL_ENTRIES;
            }
        };

    private StaticBlockEntityCache() {
    }

    /**
     * Zero-allocation lookup for standard non-profile vanilla skulls (Audit H10).
     */
    public static RenderType getCachedVanillaSkull(SkullBlock.Types type) {
        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (epoch != cachedEpoch) {
            Arrays.fill(VANILLA_SKULL_TYPES, null);
            cachedEpoch = epoch;
            return null;
        }
        return VANILLA_SKULL_TYPES[type.ordinal()];
    }

    public static void putCachedVanillaSkull(SkullBlock.Types type, RenderType renderType) {
        if (renderType != null) {
            cachedEpoch = LudicrousBootstrap.fontReloadEpoch();
            VANILLA_SKULL_TYPES[type.ordinal()] = renderType;
        }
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
        Arrays.fill(VANILLA_SKULL_TYPES, null);
        SKULL_RENDER_TYPES.clear();
        cachedEpoch = -1;
    }

    public static int skullCacheSize() {
        return SKULL_RENDER_TYPES.size();
    }

    public static boolean sameKey(SkullKey a, SkullKey b) {
        return Objects.equals(a, b);
    }
}
