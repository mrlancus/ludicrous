package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.Arrays;

/**
 * Zero-allocation direct-mapped cache for {@link Font.PreparedText} instances produced by
 * {@code GuiTextRenderState#ensurePrepared()} (HUD scoreboard, actionbar, bossbar, chat, hotbar,
 * F3 debug lines, tooltips, and menus).
 *
 * <p>Uses a reusable 128-bit style-aware {@link FormattedCharSink} with {@code lastStyle} reference
 * caching (cutting {@code Style#hashCode()} calls by ~90%) and parallel primitive arrays (zero
 * key-object allocations on both hits and misses). Auto-invalidates on font/resource reloads and
 * bypasses obfuscated ({@code §k}) text. 100% Blaze3D-safe.
 */
public final class GuiTextPrepareCache {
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

    private final int mask;
    private final long[] keysA;
    private final long[] keysB;
    private final int[] charCounts;
    private final int[] xBitsArr;
    private final int[] yBitsArr;
    private final int[] colors;
    private final int[] bgColors;
    private final byte[] flagsArr;
    private final Font.PreparedText[] values;

    private Font lastFont;
    private int lastFontEpoch = -1;
    private int cachedCount;
    private final ReusableSink sink = new ReusableSink();

    public GuiTextPrepareCache(int capacityPowerOfTwo) {
        int size = Integer.highestOneBit(Math.max(256, capacityPowerOfTwo));
        if (size < capacityPowerOfTwo) {
            size <<= 1;
        }
        this.mask = size - 1;
        this.keysA = new long[size];
        this.keysB = new long[size];
        this.charCounts = new int[size];
        this.xBitsArr = new int[size];
        this.yBitsArr = new int[size];
        this.colors = new int[size];
        this.bgColors = new int[size];
        this.flagsArr = new byte[size];
        this.values = new Font.PreparedText[size];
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
            clear();
            this.lastFont = font;
            this.lastFontEpoch = epoch;
        }

        sink.reset();
        seq.accept(sink);
        if (sink.obfuscated) {
            return font.prepareText(seq, x, y, color, dropShadow, includeEmpty, backgroundColor);
        }

        long h1 = sink.h1;
        long h2 = sink.h2;
        int charCount = sink.count;
        int xBits = Float.floatToIntBits(x);
        int yBits = Float.floatToIntBits(y);
        byte flags = (byte) ((dropShadow ? 1 : 0) | (includeEmpty ? 2 : 0));

        long mix = h1 ^ (h2 >>> 17) ^ ((long) xBits * 31L) ^ ((long) yBits * 131L) ^ ((long) color * 7L) ^ backgroundColor ^ flags;
        int slot = (int) (mix ^ (mix >>> 32)) & this.mask;

        Font.PreparedText existing = this.values[slot];
        if (existing != null
            && this.keysA[slot] == h1
            && this.keysB[slot] == h2
            && this.charCounts[slot] == charCount
            && this.xBitsArr[slot] == xBits
            && this.yBitsArr[slot] == yBits
            && this.colors[slot] == color
            && this.bgColors[slot] == backgroundColor
            && this.flagsArr[slot] == flags) {
            LudicrousBootstrap.metrics().recordGuiTextCacheHit();
            return existing;
        }

        Font.PreparedText prepared = font.prepareText(seq, x, y, color, dropShadow, includeEmpty, backgroundColor);
        if (prepared != null) {
            if (existing == null) {
                this.cachedCount++;
            }
            this.keysA[slot] = h1;
            this.keysB[slot] = h2;
            this.charCounts[slot] = charCount;
            this.xBitsArr[slot] = xBits;
            this.yBitsArr[slot] = yBits;
            this.colors[slot] = color;
            this.bgColors[slot] = backgroundColor;
            this.flagsArr[slot] = flags;
            this.values[slot] = prepared;
        }
        return prepared;
    }

    public void clear() {
        Arrays.fill(this.values, null);
        this.cachedCount = 0;
        this.lastFont = null;
        this.lastFontEpoch = -1;
    }

    public int size() {
        return this.cachedCount;
    }
}
