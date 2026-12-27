package com.ludicrous.mixin.client.hypixel.hologram;

//? if <26.3 {
import com.ludicrous.client.LudicrousClient;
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
 * On Minecraft 26.3+, nametags are unified into {@code TextFeatureRenderer} and handled by
 * {@code TextFeatureBatchCacheMixin}.
 */
@Mixin(NameTagFeatureRenderer.class)
public final class HologramTextCacheMixin {
    @Unique
    private static final HologramTextCache LUDICROUS_CACHE = new HologramTextCache(1024);

    static {
        LudicrousClient.registerFontCacheClearHook(LUDICROUS_CACHE::clear);
        LudicrousClient.registerWorldCacheClearHook(LUDICROUS_CACHE::clear);
    }

    @Inject(method = "prepareText", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$getCachedPreparedText(
        Font font,
        NameTagFeatureRenderer.Submit submit,
        CallbackInfoReturnable<Font.PreparedText> cir
    ) {
        if (font == null || submit == null || submit.text() == null) {
            return;
        }
        Font.PreparedText prepared = LUDICROUS_CACHE.getOrPrepareDirect(
            font,
            submit.text(),
            submit.x(),
            submit.y(),
            submit.color(),
            submit.backgroundColor()
        );
        if (prepared != null) {
            cir.setReturnValue(prepared);
        }
    }
}
//?}
