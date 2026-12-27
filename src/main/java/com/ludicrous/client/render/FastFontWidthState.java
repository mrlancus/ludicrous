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
    private final StringSplitter.WidthProvider widthProvider;
    private final float[] asciiNormalWidths = new float[128];
    private final float[] asciiBoldWidths = new float[128];
    private int cachedEpoch = -1;

    private final ThreadLocal<WidthSink> sinkLocal = ThreadLocal.withInitial(WidthSink::new);

    public FastFontWidthState(StringSplitter.WidthProvider widthProvider) {
        this.widthProvider = widthProvider;
    }

    private void ensureAsciiTableCurrent() {
        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (epoch != this.cachedEpoch) {
            Arrays.fill(this.asciiNormalWidths, -1.0f);
            Arrays.fill(this.asciiBoldWidths, -1.0f);
            this.cachedEpoch = epoch;
        }
    }

    float getGlyphWidth(int codePoint, Style style) {
        if (codePoint >= 0 && codePoint < 128 && style != null
            && FontDescription.DEFAULT.equals(style.getFont())) {
            boolean bold = style.isBold();
            float[] table = bold ? this.asciiBoldWidths : this.asciiNormalWidths;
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
        ensureAsciiTableCurrent();

        int len = text.length();
        float total = 0.0f;
        boolean plainAscii = true;
        float[] normal = this.asciiNormalWidths;
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c >= 128 || c == '\u00A7') {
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
        sink.total = 0.0f;
        StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
        return sink.total;
    }

    public float measureFormattedText(FormattedText text) {
        if (text == null) {
            return 0.0f;
        }
        ensureAsciiTableCurrent();
        WidthSink sink = this.sinkLocal.get();
        sink.owner = this;
        sink.total = 0.0f;
        StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
        return sink.total;
    }

    public float measureCharSequence(FormattedCharSequence text) {
        if (text == null) {
            return 0.0f;
        }
        ensureAsciiTableCurrent();
        WidthSink sink = this.sinkLocal.get();
        sink.owner = this;
        sink.total = 0.0f;
        text.accept(sink);
        return sink.total;
    }

    private static final class WidthSink implements FormattedCharSink {
        FastFontWidthState owner;
        float total;

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            this.total += this.owner.getGlyphWidth(codePoint, style);
            return true;
        }
    }
}
