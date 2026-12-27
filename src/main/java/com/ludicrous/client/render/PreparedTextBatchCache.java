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
 * <p>Uses a reusable 128-bit style-aware {@link FormattedCharSink} fingerprinter (zero per-call
 * sink allocation, Audit M5), auto-invalidates on {@link LudicrousBootstrap#fontReloadEpoch()}
 * changes (Audit C3), and bypasses obfuscated ({@code §k}) text. 100% Blaze3D-safe.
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

    private static final class ReusableSink implements FormattedCharSink {
        long h1;
        long h2;
        int count;
        boolean obfuscated;
        Style lastStyle;
        int lastStyleHash;

        void reset() {
            this.h1 = 0xcbf29ce484222325L;
            this.h2 = 0x100000001b3L;
            this.count = 0;
            this.obfuscated = false;
            this.lastStyle = null;
            this.lastStyleHash = 0;
        }

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            int styleHash;
            if (style == this.lastStyle) {
                styleHash = this.lastStyleHash;
            } else {
                if (style != null && style.isObfuscated()) {
                    this.obfuscated = true;
                    return false;
                }
                styleHash = style != null ? style.hashCode() : 0;
                this.lastStyle = style;
                this.lastStyleHash = styleHash;
            }
            long a = this.h1;
            a ^= codePoint;
            a *= 0x100000001b3L;
            a ^= styleHash;
            a *= 0x100000001b3L;
            this.h1 = a;

            this.h2 = this.h2 * 0x9e3779b97f4a7c15L + (((long) codePoint << 32) ^ (styleHash & 0xffffffffL));
            this.count++;
            return true;
        }
    }

    private Font lastFont;
    private int lastFontEpoch = -1;
    private final int maxEntries;
    private final ReusableSink reusableSink = new ReusableSink();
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
        ReusableSink sink = new ReusableSink();
        sink.reset();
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

    private TextFingerprint fingerprintReusable(
        FormattedCharSequence seq,
        float x,
        float y,
        int color,
        boolean dropShadow,
        int backgroundColor
    ) {
        reusableSink.reset();
        seq.accept(reusableSink);
        if (reusableSink.obfuscated) {
            return null;
        }
        return new TextFingerprint(
            reusableSink.h1,
            reusableSink.h2,
            reusableSink.count,
            Float.floatToIntBits(x),
            Float.floatToIntBits(y),
            color,
            dropShadow,
            backgroundColor
        );
    }

    /**
     * Zero-lambda fast path for {@code TextFeatureRenderer#buildGroup}.
     */
    public Font.PreparedText getOrPrepareDirect(
        Font font,
        FormattedCharSequence seq,
        float x,
        float y,
        int color,
        boolean dropShadow,
        int backgroundColor
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.render.immediateModeBatching || font == null || seq == null) {
            return font.prepareText(seq, x, y, color, dropShadow, false, backgroundColor);
        }

        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (font != this.lastFont || epoch != this.lastFontEpoch) {
            this.lru.clear();
            this.lastFont = font;
            this.lastFontEpoch = epoch;
        }

        TextFingerprint key = fingerprintReusable(seq, x, y, color, dropShadow, backgroundColor);
        if (key == null) {
            return font.prepareText(seq, x, y, color, dropShadow, false, backgroundColor);
        }

        Font.PreparedText cached = this.lru.get(key);
        if (cached != null) {
            LudicrousBootstrap.metrics().recordBatchedTextDraw();
            return cached;
        }

        Font.PreparedText prepared = font.prepareText(seq, x, y, color, dropShadow, false, backgroundColor);
        if (prepared != null) {
            this.lru.put(key, prepared);
        }
        return prepared;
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

        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (font != this.lastFont || epoch != this.lastFontEpoch) {
            this.lru.clear();
            this.lastFont = font;
            this.lastFontEpoch = epoch;
        }

        TextFingerprint key = fingerprintReusable(seq, x, y, color, dropShadow, backgroundColor);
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
        lastFontEpoch = -1;
    }
}
