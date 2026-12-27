package com.ludicrous.mixin.client.ui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional compact top-left live HUD pill rendered strictly through Minecraft 26.2's
 * {@link GuiGraphicsExtractor} (Blaze3D-only). Throttles string formatting to 4 Hz so enabling
 * the telemetry pill adds virtually zero CPU/GC overhead (Audit L6).
 */
@Mixin(Hud.class)
public final class HudOverlayMixin {
    @Unique
    private static final long LUDICROUS_PILL_REFRESH_MS = 250L;
    @Unique
    private long ludicrous$lastPillUpdateMs;
    @Unique
    private String ludicrous$cachedPillText = "";
    @Unique
    private int ludicrous$cachedPillWidth;
    @Unique
    private int ludicrous$cachedAccentColor = 0xFF34D8C5;
    @Unique
    private int ludicrous$cachedBorderColor = 0x5534D8C5;
    @Unique
    private boolean ludicrous$lastMasterState = true;
    @Unique
    private int ludicrous$lastFontEpoch = -1;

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
        if (mc == null || mc.gui == null || mc.gui.hud.isHidden()
            || mc.gui.screen() instanceof LevelLoadingScreen
            || mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        Font font = mc.font;
        long now = System.currentTimeMillis();
        int fontEpoch = LudicrousBootstrap.fontReloadEpoch();
        boolean master = LudicrousBootstrap.isMasterEnabled();
        if (now - this.ludicrous$lastPillUpdateMs >= LUDICROUS_PILL_REFRESH_MS
            || master != this.ludicrous$lastMasterState
            || fontEpoch != this.ludicrous$lastFontEpoch
            || this.ludicrous$cachedPillText.isEmpty()) {
            this.ludicrous$lastPillUpdateMs = now;
            this.ludicrous$lastMasterState = master;
            this.ludicrous$lastFontEpoch = fontEpoch;
            int fps = mc.getFps();
            if (!master) {
                String keyHint = cfg.general.liveToggleKey.isEnabled()
                    ? " (" + cfg.general.liveToggleKey.displayName() + " to resume)"
                    : "";
                this.ludicrous$cachedPillText = "Ludicrous [PAUSED] • " + fps + " FPS" + keyHint;
                this.ludicrous$cachedAccentColor = 0xFFFFAA44;
                this.ludicrous$cachedBorderColor = 0x55FFAA44;
            } else {
                LudicrousRuntimeMetrics.Snapshot snap = LudicrousBootstrap.metrics().snapshot();
                this.ludicrous$cachedPillText = "Ludicrous [%s] • %d FPS • E:%d BE:%d P:%d • Txt:%d • LM:%.0f%%".formatted(
                    LudicrousBootstrap.effectivePreset().displayName(),
                    fps,
                    snap.culledEntities(),
                    snap.totalCulledBlockEntities(),
                    snap.culledParticles(),
                    snap.totalCachedTextDraws(),
                    snap.lightmapSkipPercent()
                );
                this.ludicrous$cachedAccentColor = 0xFF34D8C5;
                this.ludicrous$cachedBorderColor = 0x5534D8C5;
            }
            this.ludicrous$cachedPillWidth = font.width(this.ludicrous$cachedPillText);
        }

        int padX = 5;
        int padY = 3;
        int x = 6;
        int y = 6;
        int w = this.ludicrous$cachedPillWidth + padX * 2 + 3;
        int h = font.lineHeight + padY * 2;

        graphics.fill(x, y, x + w, y + h, 0xAA0D141C);
        graphics.fill(x, y, x + 2, y + h, this.ludicrous$cachedAccentColor);
        graphics.outline(x, y, w, h, this.ludicrous$cachedBorderColor);
        graphics.text(font, this.ludicrous$cachedPillText, x + padX + 2, y + padY, 0xFFF2F6FA);
    }
}
