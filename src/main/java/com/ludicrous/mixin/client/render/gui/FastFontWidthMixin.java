package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

/**
 * Eliminates per-call {@code new MutableFloat()} and capturing lambda allocations in all three
 * {@link StringSplitter#stringWidth} overloads AND caches default-font ASCII glyph advance widths
 * (normal + bold, auto-invalidated on {@link LudicrousBootstrap#fontReloadEpoch()}).
 * 100% vanilla-exact widths including Unicode, custom fonts, bold, and formatting codes.
 */
@Mixin(StringSplitter.class)
public final class FastFontWidthMixin {
    @Shadow
    @Final
    private StringSplitter.WidthProvider widthProvider;

    @Unique
    private final float[] ludicrous$asciiNormalWidths = new float[128];

    @Unique
    private final float[] ludicrous$asciiBoldWidths = new float[128];

    @Unique
    private int ludicrous$cachedEpoch = -1;

    @Unique
    private final ThreadLocal<LudicrousWidthSink> ludicrous$sinkLocal =
        ThreadLocal.withInitial(LudicrousWidthSink::new);

    @Unique
    private static final class LudicrousWidthSink implements FormattedCharSink {
        FastFontWidthMixin owner;
        float total;

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            this.total += this.owner.ludicrous$getGlyphWidth(codePoint, style);
            return true;
        }
    }

    @Unique
    private void ludicrous$ensureAsciiTableCurrent() {
        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (epoch != this.ludicrous$cachedEpoch) {
            Arrays.fill(this.ludicrous$asciiNormalWidths, -1.0f);
            Arrays.fill(this.ludicrous$asciiBoldWidths, -1.0f);
            this.ludicrous$cachedEpoch = epoch;
        }
    }

    @Unique
    float ludicrous$getGlyphWidth(int codePoint, Style style) {
        if (codePoint >= 0 && codePoint < 128 && style != null
            && FontDescription.DEFAULT.equals(style.getFont())) {
            boolean bold = style.isBold();
            float[] table = bold ? this.ludicrous$asciiBoldWidths : this.ludicrous$asciiNormalWidths;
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

    @Inject(method = "stringWidth(Ljava/lang/String;)F", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastStringWidth(String text, CallbackInfoReturnable<Float> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.guiTextAndFontCache) {
            return;
        }
        if (text == null || text.isEmpty()) {
            cir.setReturnValue(0.0f);
            return;
        }
        ludicrous$ensureAsciiTableCurrent();

        // Ultra-fast zero-allocation loop for plain ASCII strings without formatting codes (§)
        int len = text.length();
        float total = 0.0f;
        boolean plainAscii = true;
        float[] normal = this.ludicrous$asciiNormalWidths;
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
            cir.setReturnValue(total);
            return;
        }

        LudicrousWidthSink sink = this.ludicrous$sinkLocal.get();
        sink.owner = this;
        sink.total = 0.0f;
        StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
        cir.setReturnValue(sink.total);
    }

    @Inject(method = "stringWidth(Lnet/minecraft/network/chat/FormattedText;)F", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastFormattedTextWidth(FormattedText text, CallbackInfoReturnable<Float> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.guiTextAndFontCache) {
            return;
        }
        if (text == null) {
            cir.setReturnValue(0.0f);
            return;
        }
        ludicrous$ensureAsciiTableCurrent();
        LudicrousWidthSink sink = this.ludicrous$sinkLocal.get();
        sink.owner = this;
        sink.total = 0.0f;
        StringDecomposer.iterateFormatted(text, Style.EMPTY, sink);
        cir.setReturnValue(sink.total);
    }

    @Inject(method = "stringWidth(Lnet/minecraft/util/FormattedCharSequence;)F", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastCharSeqWidth(FormattedCharSequence text, CallbackInfoReturnable<Float> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.guiTextAndFontCache) {
            return;
        }
        if (text == null) {
            cir.setReturnValue(0.0f);
            return;
        }
        ludicrous$ensureAsciiTableCurrent();
        LudicrousWidthSink sink = this.ludicrous$sinkLocal.get();
        sink.owner = this;
        sink.total = 0.0f;
        text.accept(sink);
        cir.setReturnValue(sink.total);
    }
}
