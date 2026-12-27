package com.ludicrous.mixin.client.ui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Appends a concise, opt-in {@code [Ludicrous]} telemetry line to the left F3 debug screen
 * so players can immediately verify the active preset, worker budget, and live counters.
 */
@Mixin(DebugScreenOverlay.class)
public final class DebugScreenOverlayMixin {
    @Inject(method = "extractLines", at = @At("HEAD"))
    private void ludicrous$appendF3TelemetryLine(
        GuiGraphicsExtractor graphics,
        List<String> lines,
        boolean leftSide,
        //? if >=26.3 {
        /*int yOffset,*/
        //?}
        CallbackInfo ci
    ) {
        if (!leftSide || lines == null) {
            return;
        }
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.showF3DebugLine) {
            return;
        }

        try {
            if (!LudicrousBootstrap.isMasterEnabled()) {
                lines.add("[Ludicrous] PAUSED (Master Switch OFF)");
                return;
            }
            LudicrousRuntimeMetrics.Snapshot snap = LudicrousBootstrap.metrics().snapshot();
            int workers = snap.governedWorkerThreads() > 0
                ? snap.governedWorkerThreads()
                : LudicrousBootstrap.effectiveWorkerThreads();
            lines.add("[Ludicrous] %s | Workers:%d | %s".formatted(
                LudicrousBootstrap.effectivePreset().displayName(),
                workers,
                snap.f3CompactSummary()
            ));
        } catch (UnsupportedOperationException ignored) {
            // Defensive guard if another mod swaps in an unmodifiable list
        }
    }
}
