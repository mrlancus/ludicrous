package com.ludicrous.client.hypixel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.contents.KeybindContents;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Bounded LRU cache for laid-out {@link Font.PreparedText} glyph geometry on floating nametags
 * and Hypixel Skyblock holograms.
 *
 * <p>Skips caching for obfuscated ({@code §k}) animated text (both {@code Style#isObfuscated()}
 * and legacy literal {@code §k} sequences), dynamic {@link KeybindContents}, and async
 * {@link FontDescription.PlayerSprite} head icons; auto-invalidates on
 * {@link LudicrousBootstrap#fontReloadEpoch()} and world changes (Audit C3).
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
    private int lastFontEpoch = -1;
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

    /**
     * Zero-lambda fast lookup + prepare path for {@code NameTagFeatureRenderer}.
     */
    public Font.PreparedText getOrPrepareDirect(
        Font font,
        Component text,
        float x,
        float y,
        int color,
        int backgroundColor
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.hypixel.hologramGlyphLayoutCache || font == null || text == null) {
            return null;
        }

        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (font != this.lastFont || epoch != this.lastFontEpoch) {
            this.lru.clear();
            this.lastFont = font;
            this.lastFontEpoch = epoch;
        }
        this.currentMaxEntries = Math.max(128, cfg.hypixel.hologramCacheMaxEntries);

        CacheKey key = CacheKey.of(text, x, y, color, backgroundColor);
        Font.PreparedText cached = this.lru.get(key);
        if (cached != null) {
            LudicrousBootstrap.metrics().recordCachedHologramDraw();
            return cached;
        }

        // Only scan for dynamic/uncacheable content on cache miss — cached entries are guaranteed static
        if (isUncacheable(text)) {
            return null;
        }

        Font.PreparedText prepared = font.prepareText(
            text.getVisualOrderText(),
            x,
            y,
            color,
            false,
            false,
            backgroundColor
        );
        if (prepared != null) {
            this.lru.put(key, prepared);
        }
        return prepared;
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
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.hypixel.hologramGlyphLayoutCache) {
            return supplier.get();
        }
        if (font == null || text == null) {
            return supplier.get();
        }

        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (font != this.lastFont || epoch != this.lastFontEpoch) {
            this.lru.clear();
            this.lastFont = font;
            this.lastFontEpoch = epoch;
        }
        this.currentMaxEntries = Math.max(128, cfg.hypixel.hologramCacheMaxEntries);

        CacheKey key = CacheKey.of(text, x, y, color, backgroundColor);
        Font.PreparedText cached = this.lru.get(key);
        if (cached != null) {
            LudicrousBootstrap.metrics().recordCachedHologramDraw();
            return cached;
        }

        if (isUncacheable(text)) {
            return supplier.get();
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
        this.lastFontEpoch = -1;
    }

    public int size() {
        return this.lru.size();
    }

    /**
     * Returns {@code true} if the {@link Component} tree contains obfuscated ({@code §k}) text,
     * dynamic {@link KeybindContents}, or async {@link FontDescription.PlayerSprite} head icons.
     */
    public static boolean isUncacheable(Component component) {
        if (component == null) {
            return false;
        }
        if (component.getStyle().isObfuscated()
            || component.getStyle().getFont() instanceof FontDescription.PlayerSprite) {
            return true;
        }
        ComponentContents contents = component.getContents();
        if (contents instanceof KeybindContents) {
            return true;
        }
        if (contents instanceof ObjectContents obj) {
            if (obj.contents().fontDescription() instanceof FontDescription.PlayerSprite) {
                return true;
            }
            if (obj.fallback().isPresent() && isUncacheable(obj.fallback().get())) {
                return true;
            }
        } else if (contents instanceof PlainTextContents plain) {
            if (containsLegacyObfuscatedCode(plain.text())) {
                return true;
            }
        } else if (contents instanceof TranslatableContents tr) {
            for (Object arg : tr.getArgs()) {
                if (arg instanceof Component c && isUncacheable(c)) {
                    return true;
                }
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (isUncacheable(sibling)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks recursively whether a {@link Component} tree contains any obfuscated ({@code §k})
     * style segment or legacy {@code §k} literal sequence whose glyphs randomize every frame.
     */
    public static boolean containsObfuscatedStyle(Component component) {
        if (component == null) {
            return false;
        }
        if (component.getStyle().isObfuscated()) {
            return true;
        }
        if (component.getContents() instanceof PlainTextContents plain) {
            String literal = plain.text();
            if (containsLegacyObfuscatedCode(literal)) {
                return true;
            }
        }
        for (Component sibling : component.getSiblings()) {
            if (containsObfuscatedStyle(sibling)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsLegacyObfuscatedCode(String s) {
        if (s == null || s.length() < 2) {
            return false;
        }
        int idx = s.indexOf('\u00A7');
        while (idx >= 0 && idx + 1 < s.length()) {
            char code = s.charAt(idx + 1);
            if (code == 'k' || code == 'K') {
                return true;
            }
            idx = s.indexOf('\u00A7', idx + 2);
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
