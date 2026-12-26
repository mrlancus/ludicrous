package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Bounded LRU cache for {@link Font.PreparedText} instances produced by Minecraft 26.2's
 * {@code TextFeatureRenderer} (signs, 3D world text, boards).
 *
 * <p>Uses a lightweight 128-bit style-aware {@link FormattedCharSink} fingerprinter so unchanged
 * sign/world text lines skip per-frame glyph shaping while obfuscated ({@code §k}) text always
 * bypasses the cache. 100% Blaze3D-safe (zero raw OpenGL calls).
 */
public final class PreparedTextBatchCache {
    public record TextFingerprint(
        long hashA,
        long hashB,
        int charCount,
        int xBits,
        int yBits,
        int color,
        boolean dropShadow,
        int backgroundColor
    ) {
    }

    private Font lastFont;
    private final int maxEntries;
    private final LinkedHashMap<TextFingerprint, Font.PreparedText> lru;

    public PreparedTextBatchCache(int maxEntries) {
        this.maxEntries = Math.max(128, maxEntries);
        this.lru = new LinkedHashMap<>(256, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<TextFingerprint, Font.PreparedText> eldest) {
                return size() > PreparedTextBatchCache.this.maxEntries;
            }
        };
    }

    /**
     * Computes a collision-resistant 128-bit fingerprint of a {@link FormattedCharSequence},
     * returning {@code null} if any glyph uses obfuscated ({@code §k}) formatting.
     */
    public static TextFingerprint fingerprint(
        FormattedCharSequence seq,
        float x,
        float y,
        int color,
        boolean dropShadow,
        int backgroundColor
    ) {
        if (seq == null) {
            return null;
        }
        final class Sink implements FormattedCharSink {
            long h1 = 0xcbf29ce484222325L;
            long h2 = 0x100000001b3L;
            int count = 0;
            boolean obfuscated = false;

            @Override
            public boolean accept(int index, Style style, int codePoint) {
                if (style != null && style.isObfuscated()) {
                    obfuscated = true;
                    return false;
                }
                int styleHash = style != null ? style.hashCode() : 0;
                h1 ^= codePoint;
                h1 *= 0x100000001b3L;
                h1 ^= styleHash;
                h1 *= 0x100000001b3L;

                h2 = h2 * 0x9e3779b97f4a7c15L + ((long) codePoint << 32) ^ (styleHash & 0xffffffffL);
                count++;
                return true;
            }
        }

        Sink sink = new Sink();
        seq.accept(sink);
        if (sink.obfuscated) {
            return null;
        }
        return new TextFingerprint(
            sink.h1,
            sink.h2,
            sink.count,
            Float.floatToIntBits(x),
            Float.floatToIntBits(y),
            color,
            dropShadow,
            backgroundColor
        );
    }

    public Font.PreparedText getOrPrepare(
        Font font,
        FormattedCharSequence seq,
        float x,
        float y,
        int color,
        boolean dropShadow,
        int backgroundColor,
        Supplier<Font.PreparedText> supplier
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.render.immediateModeBatching || font == null || seq == null) {
            return supplier.get();
        }

        if (font != this.lastFont) {
            this.lru.clear();
            this.lastFont = font;
        }

        TextFingerprint key = fingerprint(seq, x, y, color, dropShadow, backgroundColor);
        if (key == null) {
            return supplier.get();
        }

        Font.PreparedText cached = this.lru.get(key);
        if (cached != null) {
            LudicrousBootstrap.metrics().recordBatchedTextDraw();
            return cached;
        }

        Font.PreparedText prepared = supplier.get();
        if (prepared != null) {
            this.lru.put(key, prepared);
        }
        return prepared;
    }

    public int size() {
        return lru.size();
    }

    public void clear() {
        lru.clear();
        lastFont = null;
    }
}
