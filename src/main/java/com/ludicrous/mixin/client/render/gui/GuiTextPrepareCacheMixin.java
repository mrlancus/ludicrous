package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.client.LudicrousClient;
import com.ludicrous.client.render.GuiTextPrepareCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.state.gui.GuiTextRenderState;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Reuses laid-out {@link Font.PreparedText} across frames inside {@link GuiTextRenderState#ensurePrepared}
 * so unchanged HUD scoreboards, actionbars, bossbars, chat, hotbar counts, F3 debug lines, and
 * menus skip redundant per-frame glyph shaping. 100% Blaze3D-safe.
 */
@Mixin(GuiTextRenderState.class)
public final class GuiTextPrepareCacheMixin {
    @Unique
    private static final GuiTextPrepareCache LUDICROUS_GUI_TEXT_CACHE = new GuiTextPrepareCache(2048);

    static {
        LudicrousClient.registerFontCacheClearHook(LUDICROUS_GUI_TEXT_CACHE::clear);
        LudicrousClient.registerWorldCacheClearHook(LUDICROUS_GUI_TEXT_CACHE::clear);
    }

    @Redirect(
        method = "ensurePrepared",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Font;prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;"
        )
    )
    private Font.PreparedText ludicrous$cacheGuiPreparedText(
        Font font,
        FormattedCharSequence text,
        float x,
        float y,
        int color,
        boolean dropShadow,
        boolean includeEmpty,
        int backgroundColor
    ) {
        return LUDICROUS_GUI_TEXT_CACHE.getOrPrepare(
            font,
            text,
            x,
            y,
            color,
            dropShadow,
            includeEmpty,
            backgroundColor
        );
    }
}
