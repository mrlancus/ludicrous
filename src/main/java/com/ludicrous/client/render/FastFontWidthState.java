package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;

import java.util.Arrays;

/**
 * Per-{@link StringSplitter} ASCII glyph width table and reusable {@link FormattedCharSink}
 * kept outside {@code com.ludicrous.mixin.*} so SpongeMixin never attempts to classload a helper
 * class from the mixin package at runtime.
 */
public final class FastFontWidthState {
    private static final class AsciiTables {
        final int epoch;
        final float[] normal;
        final float[] bold;

        AsciiTables(int epoch) {
            this.epoch = epoch;
            this.normal = new float[128];
            this.bold = new float[128];
            Arrays.fill(this.normal, -1.0f);
            Arrays.fill(this.bold, -1.0f);
        }
    }

    private final StringSplitter.WidthProvider widthProvider;
    private volatile AsciiTables tables = new AsciiTables(-1);
    private final ThreadLocal<WidthSink> sinkLocal = ThreadLocal.withInitial(WidthSink::new);

    public FastFontWidthState(StringSplitter.WidthProvider widthProvider) {
        this.widthProvider = widthProvider;
    }

    private AsciiTables currentTables() {
        int epoch = LudicrousBootstrap.fontReloadEpoch();
        AsciiTables current = this.tables;
        if (current.epoch != epoch) {
            current = new AsciiTables(epoch);
            this.tables = current;
        }
        return current;
    }

    float getGlyphWidth(AsciiTables current, int codePoint, Style style) {
        if (codePoint >= 0 && codePoint < 128 && style != null
            && FontDescription.DEFAULT.equals(style.getFont())) {
            float[] table = style.isBold() ? current.bold : current.normal;
            float w = table[codePoint];
            if (w >= 0.0f) {
                return w;
            }
            w = this.widthProvider.getWidth(codePoint, style);
            table[codePoint] = w;
            return w;
        }
        return this.widthProvider.getWidth(codePoint, style);
    }

    public float measureString(String text) {
        if (text == null || text.isEmpty()) {
            return 0.0f;
        }
        AsciiTables current = currentTables();

        int len = text.length();
        float total = 0.0f;
        boolean plainAscii = true;
        float[] normal = current.normal;
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            // Note: section sign '\u00A7' (167) is already >= 128, so one check catches all non-ASCII & § codes
            if (c >= 128) {
                plainAscii = false;
                break;
            }
            float w = normal[c];
            if (w < 0.0f) {
                w = this.widthProvider.getWidth(c, Style.EMPTY);
                normal[c] = w;
            }
            total += w;
        }
        if (plainAscii) {
            return total;
        }

        WidthSink sink = this.sinkLocal.get();
        sink.owner = this;
        sink.tables = current;
        sink.total = 0.0f;
        StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
        return sink.total;
    }

    public float measureFormattedText(FormattedText text) {
        if (text == null) {
            return 0.0f;
        }
        AsciiTables current = currentTables();
        WidthSink sink = this.sinkLocal.get();
        sink.owner = this;
        sink.tables = current;
        sink.total = 0.0f;
        StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
        return sink.total;
    }

    public float measureCharSequence(FormattedCharSequence text) {
        if (text == null) {
            return 0.0f;
        }
        AsciiTables current = currentTables();
        WidthSink sink = this.sinkLocal.get();
        sink.owner = this;
        sink.tables = current;
        sink.total = 0.0f;
        text.accept(sink);
        return sink.total;
    }

    private static final class WidthSink implements FormattedCharSink {
        FastFontWidthState owner;
        AsciiTables tables;
        float total;

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            this.total += this.owner.getGlyphWidth(this.tables, codePoint, style);
            return true;
        }
    }
}
