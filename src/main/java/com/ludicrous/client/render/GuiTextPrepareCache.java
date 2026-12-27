package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.Arrays;

/**
 * Zero-allocation 2-way set-associative cache for {@link Font.PreparedText} instances produced by
 * {@code GuiTextRenderState#ensurePrepared()} (HUD scoreboard, actionbar, bossbar, chat, hotbar,
 * F3 debug lines, tooltips, and menus).
 *
 * <p>Uses a reusable 128-bit style-aware {@link FormattedCharSink} with {@link StyleHasher}
 * (zero {@code Object[10]} allocation, includes {@code FontDescription}, bails out on obfuscated
 * {@code §k} and async {@code PlayerSprite} head icons) and skips {@code includeEmpty=true} calls
 * so interactive hoverable chat/tooltip {@code ItemStack}s are never pinned in cache. 100% Blaze3D-safe.
 */
public final class GuiTextPrepareCache {
    private static final class ReusableSink implements FormattedCharSink {
        long h1;
        long h2;
        int count;
        boolean uncacheable;
        Style lastStyle;
        int lastStyleHash;

        void reset() {
            this.h1 = 0xcbf29ce484222325L;
            this.h2 = 0x100000001b3L;
            this.count = 0;
            this.uncacheable = false;
            this.lastStyle = null;
            this.lastStyleHash = 0;
        }

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            int styleHash;
            if (style == this.lastStyle) {
                styleHash = this.lastStyleHash;
            } else {
                if (StyleHasher.isDynamicOrUncacheable(style)) {
                    this.uncacheable = true;
                    return false;
                }
                styleHash = StyleHasher.visualHash(style);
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
    private int evictToggle;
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
        // Never cache includeEmpty=true (hover/click chat components that may pin HoverEvent ItemStacks)
        if (!LudicrousBootstrap.guiTextCacheActive || includeEmpty || font == null || seq == null) {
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
        if (sink.uncacheable) {
            return font.prepareText(seq, x, y, color, dropShadow, false, backgroundColor);
        }

        long h1 = sink.h1;
        long h2 = sink.h2;
        int charCount = sink.count;
        int xBits = Float.floatToIntBits(x);
        int yBits = Float.floatToIntBits(y);
        byte flags = (byte) (dropShadow ? 1 : 0);

        long mix = h1 ^ (h2 >>> 17) ^ ((long) xBits * 31L) ^ ((long) yBits * 131L) ^ ((long) color * 7L) ^ backgroundColor ^ flags;
        int slot0 = (int) (mix ^ (mix >>> 32)) & this.mask;
        int slot1 = slot0 ^ 1;

        Font.PreparedText v0 = this.values[slot0];
        if (v0 != null && matches(slot0, h1, h2, charCount, xBits, yBits, color, backgroundColor, flags)) {
            LudicrousBootstrap.metrics().recordGuiTextCacheHit();
            return v0;
        }
        Font.PreparedText v1 = this.values[slot1];
        if (v1 != null && matches(slot1, h1, h2, charCount, xBits, yBits, color, backgroundColor, flags)) {
            LudicrousBootstrap.metrics().recordGuiTextCacheHit();
            return v1;
        }

        Font.PreparedText prepared = font.prepareText(seq, x, y, color, dropShadow, false, backgroundColor);
        if (prepared != null) {
            int target;
            if (v0 == null) {
                target = slot0;
                this.cachedCount++;
            } else if (v1 == null) {
                target = slot1;
                this.cachedCount++;
            } else {
                target = ((this.evictToggle++ & 1) == 0) ? slot0 : slot1;
            }
            this.keysA[target] = h1;
            this.keysB[target] = h2;
            this.charCounts[target] = charCount;
            this.xBitsArr[target] = xBits;
            this.yBitsArr[target] = yBits;
            this.colors[target] = color;
            this.bgColors[target] = backgroundColor;
            this.flagsArr[target] = flags;
            this.values[target] = prepared;
        }
        return prepared;
    }

    private boolean matches(
        int slot,
        long h1, long h2, int charCount,
        int xBits, int yBits, int color, int backgroundColor, byte flags
    ) {
        return this.keysA[slot] == h1
            && this.keysB[slot] == h2
            && this.charCounts[slot] == charCount
            && this.xBitsArr[slot] == xBits
            && this.yBitsArr[slot] == yBits
            && this.colors[slot] == color
            && this.bgColors[slot] == backgroundColor
            && this.flagsArr[slot] == flags;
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
