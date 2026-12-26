package com.ludicrous.mixin.client.ui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.LudicrousClient;
import net.minecraft.client.Options;
import net.minecraft.client.gui.font.FontManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Invalidates all Ludicrous font/glyph/text caches immediately whenever resource packs reload
 * (F3+T), language changes, or Force Unicode Font toggles (Audit C3).
 */
@Mixin(FontManager.class)
public final class FontManagerReloadMixin {
    @Inject(method = "apply", at = @At("TAIL"))
    private void ludicrous$invalidateFontCachesOnReload(
        @Coerce Object preparation,
        ProfilerFiller profiler,
        CallbackInfo ci
    ) {
        LudicrousBootstrap.bumpFontReloadEpoch();
        LudicrousClient.clearFontCaches();
    }

    @Inject(method = "updateOptions", at = @At("TAIL"))
    private void ludicrous$invalidateFontCachesOnOptionsChange(Options options, CallbackInfo ci) {
        LudicrousBootstrap.bumpFontReloadEpoch();
        LudicrousClient.clearFontCaches();
    }
}
