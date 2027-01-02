package com.ludicrous.mixin.client.render.batching;

import com.ludicrous.client.LudicrousClient;
import com.ludicrous.client.render.PreparedTextBatchCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Reuses laid-out {@link Font.PreparedText} glyph geometry inside {@link TextFeatureRenderer#buildGroup}
 * for unchanged signs and 3D world text. 100% Blaze3D-safe; auto-yields if ImmediatelyFast is installed.
 */
@Mixin(TextFeatureRenderer.class)
public final class TextFeatureBatchCacheMixin {
    @Unique
    private static final PreparedTextBatchCache LUDICROUS_TEXT_CACHE = new PreparedTextBatchCache(2048);

    static {
        LudicrousClient.registerFontCacheClearHook(LUDICROUS_TEXT_CACHE::clear);
        LudicrousClient.registerWorldCacheClearHook(LUDICROUS_TEXT_CACHE::clear);
    }

    @Redirect(
        //? if >=26.3 {
        /*method = "renderText",*/
        //?} else {
        method = "buildGroup",
        //?}
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"
        )
    )
    //? if >=26.3 {
    /*private static Font.PreparedText ludicrous$cachePreparedWorldText(*/
    //?} else {
    private Font.PreparedText ludicrous$cachePreparedWorldText(
    //?}
        Font font,
        FormattedCharSequence text,
        float x,
        float y,
        int color,
        boolean dropShadow,
        boolean includeEmpty,
        int backgroundColor
    ) {
        if (includeEmpty) {
            return font.prepareText(text, x, y, color, dropShadow, true, backgroundColor);
        }
        return LUDICROUS_TEXT_CACHE.getOrPrepareDirect(
            font,
            text,
            x,
            y,
            color,
            dropShadow,
            backgroundColor
        );
    }
}
