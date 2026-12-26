package com.ludicrous.client.hypixel;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HologramTextCacheTest {
    @Test
    void detectsObfuscatedComponentsRecursively() {
        Component plain = Component.literal("Bazaar Agent");
        assertFalse(HologramTextCache.containsObfuscatedStyle(plain));

        Component obfuscatedLeaf = Component.literal("CLICK").withStyle(Style.EMPTY.withObfuscated(true));
        Component parent = Component.literal("Skyblock: ").append(obfuscatedLeaf);
        assertTrue(HologramTextCache.containsObfuscatedStyle(parent));
    }

    @Test
    void cacheKeysDifferentiateCoordinatesAndColors() {
        Component text = Component.literal("Auction Master");
        var k1 = HologramTextCache.CacheKey.of(text, -20.0f, 0.0f, 0xFFFFFFFF, 0x40000000);
        var k2 = HologramTextCache.CacheKey.of(text, -20.0f, 0.0f, 0xFFFFFFFF, 0x40000000);
        var k3 = HologramTextCache.CacheKey.of(text, -20.0f, 0.0f, 0xFFFFFF55, 0x40000000);
        var k4 = HologramTextCache.CacheKey.of(text, -18.0f, 0.0f, 0xFFFFFFFF, 0x40000000);

        assertEquals(k1, k2);
        assertEquals(k1.hashCode(), k2.hashCode());
        assertNotEquals(k1, k3);
        assertNotEquals(k1, k4);
    }
}
