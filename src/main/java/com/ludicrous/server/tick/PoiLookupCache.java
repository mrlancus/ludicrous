package com.ludicrous.server.tick;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;

import java.util.IdentityHashMap;

/**
 * Zero-boxing, bounded, deterministic cache for {@code PoiManager#existsAtPosition} queries.
 * Keys outer map by interned {@link ResourceKey} identity and inner map by primitive
 * {@link Long2ByteOpenHashMap} (0 = miss, 1 = false, 2 = true), eliminating {@code PoiQueryKey}
 * and {@code Boolean} allocations on every lookup (Audit L5).
 */
public final class PoiLookupCache {
    public static final byte MISS = 0;
    public static final byte FALSE = 1;
    public static final byte TRUE = 2;

    private final int maxEntries;
    private final IdentityHashMap<ResourceKey<PoiType>, Long2ByteOpenHashMap> byType = new IdentityHashMap<>(16);
    private int totalEntries;

    public PoiLookupCache(int maxEntries) {
        this.maxEntries = Math.max(128, maxEntries);
    }

    /**
     * Zero-boxing lookup returning {@link #MISS}, {@link #FALSE}, or {@link #TRUE}.
     */
    public synchronized byte getByte(ResourceKey<PoiType> typeKey, long blockPosLong) {
        Long2ByteOpenHashMap map = byType.get(typeKey);
        if (map == null) {
            return MISS;
        }
        return map.get(blockPosLong);
    }

    /**
     * Compatibility wrapper returning boxed {@link Boolean} or {@code null} on miss.
     */
    public Boolean get(ResourceKey<PoiType> typeKey, long blockPosLong) {
        byte v = getByte(typeKey, blockPosLong);
        if (v == MISS) {
            return null;
        }
        return v == TRUE ? Boolean.TRUE : Boolean.FALSE;
    }

    public synchronized void put(ResourceKey<PoiType> typeKey, long blockPosLong, boolean exists) {
        if (typeKey == null) {
            return;
        }
        if (totalEntries >= maxEntries) {
            invalidateAll();
        }
        Long2ByteOpenHashMap map = byType.get(typeKey);
        if (map == null) {
            map = new Long2ByteOpenHashMap(64);
            map.defaultReturnValue(MISS);
            byType.put(typeKey, map);
        }
        byte prev = map.put(blockPosLong, exists ? TRUE : FALSE);
        if (prev == MISS) {
            totalEntries++;
        }
    }

    public synchronized void invalidateAll() {
        byType.clear();
        totalEntries = 0;
    }

    public synchronized int size() {
        return totalEntries;
    }
}
