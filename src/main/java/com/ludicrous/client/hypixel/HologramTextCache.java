package com.ludicrous.client.hypixel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded LRU cache for laid-out {@link Font.PreparedText} glyph geometry on floating nametags
 * and Hypixel Skyblock holograms.
 *
 * <p>Skips caching for obfuscated ({@code §k}) animated text and auto-invalidates if the
 * {@link Font} instance changes (e.g., on resource pack reload) for 100% vanilla visual parity.
 */
public final class HologramTextCache {
    public record CacheKey(
        Component text,
        int xBits,
        int yBits,
        int color,
        int backgroundColor
    ) {
        public static CacheKey of(Component text, float x, float y, int color, int backgroundColor) {
            return new CacheKey(text, Float.floatToIntBits(x), Float.floatToIntBits(y), color, backgroundColor);
        }
    }

    private Font lastFont;
    private int currentMaxEntries;
    private final LinkedHashMap<CacheKey, Font.PreparedText> lru;

    public HologramTextCache(int initialMaxEntries) {
        this.currentMaxEntries = Math.max(128, initialMaxEntries);
        this.lru = new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<CacheKey, Font.PreparedText> eldest) {
                return size() > HologramTextCache.this.currentMaxEntries;
            }
        };
    }

    public Font.PreparedText getOrPrepare(
        Font font,
        Component text,
        float x,
        float y,
        int color,
        int backgroundColor,
        java.util.function.Supplier<Font.PreparedText> supplier
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.hypixel.hologramGlyphLayoutCache) {
            return supplier.get();
        }
        if (font == null || text == null || containsObfuscatedStyle(text)) {
            return supplier.get();
        }

        if (font != this.lastFont) {
            this.lru.clear();
            this.lastFont = font;
        }
        this.currentMaxEntries = Math.max(128, cfg.hypixel.hologramCacheMaxEntries);

        CacheKey key = CacheKey.of(text, x, y, color, backgroundColor);
        Font.PreparedText cached = this.lru.get(key);
        if (cached != null) {
            LudicrousBootstrap.metrics().recordCachedHologramDraw();
            return cached;
        }

        Font.PreparedText prepared = supplier.get();
        if (prepared != null) {
            this.lru.put(key, prepared);
        }
        return prepared;
    }

    public void clear() {
        this.lru.clear();
        this.lastFont = null;
    }

    public int size() {
        return this.lru.size();
    }

    /**
     * Checks recursively whether a {@link Component} tree contains any obfuscated ({@code §k})
     * style segment whose glyphs randomize every frame and therefore must not be cached.
     */
    public static boolean containsObfuscatedStyle(Component component) {
        if (component == null) {
            return false;
        }
        if (component.getStyle().isObfuscated()) {
            return true;
        }
        for (Component sibling : component.getSiblings()) {
            if (containsObfuscatedStyle(sibling)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public String toString() {
        return "HologramTextCache[size=" + lru.size() + ", max=" + currentMaxEntries + "]";
    }

    public static boolean keysEqual(CacheKey a, CacheKey b) {
        return Objects.equals(a, b);
    }
}
