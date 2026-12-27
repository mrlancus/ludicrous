package com.ludicrous.server;

import com.ludicrous.server.io.BoundedIoExecutorFactory;
import com.ludicrous.server.tick.PoiLookupCache;
import com.ludicrous.server.tick.RandomTickBitmask;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Milestone5ServerEngineTest {
    @Test
    void randomTickBitmaskTracksAll4096SectionCoordinatesAccurately() {
        RandomTickBitmask mask = new RandomTickBitmask();
        assertTrue(mask.isEmpty());
        assertEquals(0, mask.tickingCount());

        mask.set(0, 0, 0, true);
        mask.set(15, 15, 15, true);
        mask.set(7, 3, 11, true);
        // Setting same bit twice must not double-count
        mask.set(7, 3, 11, true);

        assertEquals(3, mask.tickingCount());
        assertTrue(mask.get(0, 0, 0));
        assertTrue(mask.get(15, 15, 15));
        assertTrue(mask.get(7, 3, 11));
        assertFalse(mask.get(1, 2, 3));

        mask.set(7, 3, 11, false);
        assertEquals(2, mask.tickingCount());
        assertFalse(mask.get(7, 3, 11));

        mask.clear();
        assertTrue(mask.isEmpty());
        assertFalse(mask.get(0, 0, 0));
        assertFalse(mask.get(15, 15, 15));
    }

    @Test
    void poiLookupCacheStoresAndInvalidatesDeterministically() {
        PoiLookupCache cache = new PoiLookupCache(128);
        ResourceKey<PoiType> key = ResourceKey.create(
            Registries.POINT_OF_INTEREST_TYPE,
            Identifier.fromNamespaceAndPath("minecraft", "home")
        );

        assertNull(cache.get(key, 12345L));
        cache.put(key, 12345L, true);
        assertEquals(Boolean.TRUE, cache.get(key, 12345L));
        assertEquals(1, cache.size());

        cache.invalidateAll();
        assertNull(cache.get(key, 12345L));
        assertEquals(0, cache.size());
    }

    @Test
    void boundedIoExecutorFactoryBoundsThreadsWithinSafeRange() {
        assertEquals(4, BoundedIoExecutorFactory.computeMaxIoThreads(1));
        assertEquals(4, BoundedIoExecutorFactory.computeMaxIoThreads(2));
        assertEquals(4, BoundedIoExecutorFactory.computeMaxIoThreads(4));
        assertEquals(8, BoundedIoExecutorFactory.computeMaxIoThreads(8));
        assertEquals(12, BoundedIoExecutorFactory.computeMaxIoThreads(12));
        assertEquals(16, BoundedIoExecutorFactory.computeMaxIoThreads(20));
    }
}
