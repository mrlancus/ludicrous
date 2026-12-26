package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bounded LRU cache for {@link Font.PreparedText} instances produced by Minecraft 26.2's
 * {@code GuiTextRenderState#ensurePrepared()} (HUD scoreboard, actionbar, bossbar, chat, hotbar,
 * F3 debug lines, tooltips, and menus).
 *
 * <p>Uses a reusable 128-bit style-aware {@link FormattedCharSink} fingerprinter (zero sink
 * allocation per draw), auto-invalidates on {@link LudicrousBootstrap#fontReloadEpoch()} changes
 * (F3+T / language / Force Unicode), and bypasses obfuscated ({@code §k}) text. 100% Blaze3D-safe.
 */
public final class GuiTextPrepareCache {
    public record GuiTextKey(
        long hashA,
        long hashB,
        int charCount,
        int xBits,
        int yBits,
        int color,
        boolean dropShadow,
        boolean includeEmpty,
        int backgroundColor
    ) {
    }

    private static final class ReusableSink implements FormattedCharSink {
        long h1;
        long h2;
        int count;
        boolean obfuscated;

        void reset() {
            this.h1 = 0xcbf29ce484222325L;
            this.h2 = 0x100000001b3L;
            this.count = 0;
            this.obfuscated = false;
        }

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            if (style != null && style.isObfuscated()) {
                this.obfuscated = true;
                return false;
            }
            int styleHash = style != null ? style.hashCode() : 0;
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
    private final ReusableSink sink = new ReusableSink();
    private final LinkedHashMap<GuiTextKey, Font.PreparedText> lru;

    public GuiTextPrepareCache(int maxEntries) {
        this.maxEntries = Math.max(256, maxEntries);
        this.lru = new LinkedHashMap<>(512, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<GuiTextKey, Font.PreparedText> eldest) {
                return size() > GuiTextPrepareCache.this.maxEntries;
            }
        };
    }

    public Font.PreparedText getOrPrepare(
        Font font,
        FormattedCharSequence seq,
        float x,
        float y,
        int color,
        boolean dropShadow,
        boolean includeEmpty,
        int backgroundColor
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.render.guiTextAndFontCache || font == null || seq == null) {
            return font.prepareText(seq, x, y, color, dropShadow, includeEmpty, backgroundColor);
        }

        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (font != this.lastFont || epoch != this.lastFontEpoch) {
            this.lru.clear();
            this.lastFont = font;
            this.lastFontEpoch = epoch;
        }

        sink.reset();
        seq.accept(sink);
        if (sink.obfuscated) {
            return font.prepareText(seq, x, y, color, dropShadow, includeEmpty, backgroundColor);
        }

        GuiTextKey key = new GuiTextKey(
            sink.h1,
            sink.h2,
            sink.count,
            Float.floatToIntBits(x),
            Float.floatToIntBits(y),
            color,
            dropShadow,
            includeEmpty,
            backgroundColor
        );
        Font.PreparedText cached = this.lru.get(key);
        if (cached != null) {
            LudicrousBootstrap.metrics().recordGuiTextCacheHit();
            return cached;
        }

        Font.PreparedText prepared = font.prepareText(seq, x, y, color, dropShadow, includeEmpty, backgroundColor);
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
}
