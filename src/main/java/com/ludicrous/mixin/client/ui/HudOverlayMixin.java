package com.ludicrous.mixin.client.ui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional compact top-left live HUD pill rendered strictly through Minecraft 26.2's
 * {@link GuiGraphicsExtractor} (Blaze3D-only). Hidden automatically when F3 is open or HUD is hidden.
 */
@Mixin(Hud.class)
public final class HudOverlayMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void ludicrous$extractLiveHudPill(
        GuiGraphicsExtractor graphics,
        DeltaTracker deltaTracker,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.showHudOverlay) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.gui == null || mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        Font font = mc.font;
        int fps = mc.getFps();
        String text;
        int accentColor;
        if (!cfg.general.masterEnabled) {
            String keyHint = cfg.general.liveToggleKey.isEnabled()
                ? " (" + cfg.general.liveToggleKey.displayName() + " to resume)"
                : "";
            text = "Ludicrous [PAUSED] • " + fps + " FPS" + keyHint;
            accentColor = 0xFFFFAA44;
        } else {
            LudicrousRuntimeMetrics.Snapshot snap = LudicrousBootstrap.metrics().snapshot();
            text = "Ludicrous [%s] • %d FPS • E:%d BE:%d P:%d • Holo:%d • LM:%.0f%%".formatted(
                LudicrousBootstrap.effectivePreset().displayName(),
                fps,
                snap.culledEntities(),
                snap.culledBlockEntities(),
                snap.culledParticles(),
                snap.cachedHologramDraws(),
                snap.lightmapSkipPercent()
            );
            accentColor = 0xFF34D8C5;
        }

        int padX = 5;
        int padY = 3;
        int x = 6;
        int y = 6;
        int w = font.width(text) + padX * 2 + 3;
        int h = font.lineHeight + padY * 2;

        graphics.fill(x, y, x + w, y + h, 0xAA0D141C);
        graphics.fill(x, y, x + 2, y + h, accentColor);
        graphics.outline(x, y, w, h, 0x5534D8C5);
        graphics.text(font, text, x + padX + 2, y + padY, 0xFFF2F6FA);
    }
}
