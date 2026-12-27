package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.FastFontWidthState;
import net.minecraft.client.StringSplitter;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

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
    private FastFontWidthState ludicrous$widthState;

    @Unique
    private FastFontWidthState ludicrous$getOrCreateState() {
        FastFontWidthState state = this.ludicrous$widthState;
        if (state == null) {
            state = new FastFontWidthState(this.widthProvider);
            this.ludicrous$widthState = state;
        }
        return state;
    }

    @Inject(method = "stringWidth(Ljava/lang/String;)F", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastStringWidth(String text, CallbackInfoReturnable<Float> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.guiTextAndFontCache) {
            return;
        }
        cir.setReturnValue(ludicrous$getOrCreateState().measureString(text));
    }

    @Inject(method = "stringWidth(Lnet/minecraft/network/chat/FormattedText;)F", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastFormattedTextWidth(FormattedText text, CallbackInfoReturnable<Float> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.guiTextAndFontCache) {
            return;
        }
        cir.setReturnValue(ludicrous$getOrCreateState().measureFormattedText(text));
    }

    @Inject(method = "stringWidth(Lnet/minecraft/util/FormattedCharSequence;)F", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastCharSeqWidth(FormattedCharSequence text, CallbackInfoReturnable<Float> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.guiTextAndFontCache) {
            return;
        }
        cir.setReturnValue(ludicrous$getOrCreateState().measureCharSequence(text));
    }
}
