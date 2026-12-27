package com.ludicrous.mixin.client.tick.fps;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.bootstrap.LudicrousRuntimeMetrics;
import com.ludicrous.client.tick.BackgroundFpsController;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Throttles framerate automatically when the Minecraft window is unfocused or minimized using
 * Blaze3D's {@link Window} state — zero raw GLFW/OpenGL calls and zero per-frame allocations.
 */
@Mixin(FramerateLimitTracker.class)
public final class BackgroundFpsThrottleMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "getFramerateLimit", at = @At("RETURN"), cancellable = true)
    private void ludicrous$applyBackgroundFpsCap(CallbackInfoReturnable<Integer> cir) {
        int vanillaLimit = cir.getReturnValueI();
        if (!LudicrousBootstrap.isMasterEnabled()) {
            LudicrousBootstrap.metrics().updateThrottleState(LudicrousRuntimeMetrics.ThrottleState.NORMAL, vanillaLimit);
            return;
        }
        Window window = this.minecraft != null ? this.minecraft.getWindow() : null;
        if (window == null) {
            return;
        }

        boolean focused = window.isFocused();
        //? if >=26.3 {
        /*boolean minimized = window.isIconified();*/
        //?} else {
        boolean minimized = window.isIconified() || window.isMinimized();
        //?}
        LudicrousConfig cfg = LudicrousBootstrap.config();

        int capped = BackgroundFpsController.evaluateLimit(vanillaLimit, focused, minimized, cfg);
        LudicrousRuntimeMetrics.ThrottleState state = BackgroundFpsController.evaluateState(focused, minimized, cfg);
        LudicrousBootstrap.metrics().updateThrottleState(state, capped);

        if (capped != vanillaLimit) {
            cir.setReturnValue(capped);
        }
    }
}
