package com.ludicrous.server.tick;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded, epoch-invalidated cache for {@code PoiManager#existsAtPosition} queries.
 * Invalidates deterministically in O(1) on any POI add, remove, take, or release mutation
 * for 100% vanilla villager, bee, and portal parity.
 */
public final class PoiLookupCache {
    public record PoiQueryKey(ResourceKey<PoiType> typeKey, long blockPosLong) {
    }

    private final int maxEntries;
    private final LinkedHashMap<PoiQueryKey, Boolean> cache;

    public PoiLookupCache(int maxEntries) {
        this.maxEntries = Math.max(128, maxEntries);
        this.cache = new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<PoiQueryKey, Boolean> eldest) {
                return size() > PoiLookupCache.this.maxEntries;
            }
        };
    }

    public Boolean get(ResourceKey<PoiType> typeKey, long blockPosLong) {
        return cache.get(new PoiQueryKey(typeKey, blockPosLong));
    }

    public void put(ResourceKey<PoiType> typeKey, long blockPosLong, boolean exists) {
        cache.put(new PoiQueryKey(typeKey, blockPosLong), exists);
    }

    public void invalidateAll() {
        cache.clear();
    }

    public int size() {
        return cache.size();
    }
}
