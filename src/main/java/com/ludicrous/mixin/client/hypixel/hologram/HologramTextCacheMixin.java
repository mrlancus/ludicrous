package com.ludicrous.mixin.client.hypixel.hologram;

import com.ludicrous.client.hypixel.HologramTextCache;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.NameTagFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches laid-out {@link Font.PreparedText} glyph geometry in {@link NameTagFeatureRenderer#prepareText}
 * so unchanged floating nametags and Hypixel Skyblock holograms skip redundant glyph shaping every frame.
 */
@Mixin(NameTagFeatureRenderer.class)
public final class HologramTextCacheMixin {
    @Unique
    private static final HologramTextCache LUDICROUS_CACHE = new HologramTextCache(1024);

    @Inject(method = "prepareText", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$getCachedPreparedText(
        Font font,
        NameTagFeatureRenderer.Submit submit,
        CallbackInfoReturnable<Font.PreparedText> cir
    ) {
        if (font == null || submit == null || submit.text() == null) {
            return;
        }
        Font.PreparedText prepared = LUDICROUS_CACHE.getOrPrepare(
            font,
            submit.text(),
            submit.x(),
            submit.y(),
            submit.color(),
            submit.backgroundColor(),
            () -> font.prepareText(
                submit.text().getVisualOrderText(),
                submit.x(),
                submit.y(),
                submit.color(),
                false,
                false,
                submit.backgroundColor()
            )
        );
        if (prepared != null) {
            cir.setReturnValue(prepared);
        }
    }
}
