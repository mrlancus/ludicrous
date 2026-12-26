package com.ludicrous.mixin.client.tick.debug;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Short-circuits {@link DebugRenderer#emitGizmos} when zero debug renderers are active and
 * the enabled debug-entry version is unchanged, eliminating per-frame {@code DebugValueAccess}
 * allocations and empty list iteration during normal gameplay.
 */
@Mixin(DebugRenderer.class)
public final class DebugRendererSkipMixin {
    @Shadow
    @Final
    private List<DebugRenderer.SimpleDebugRenderer> renderers;

    @Shadow
    private long lastDebugEntriesVersion;

    @Inject(method = "emitGizmos", at = @At("HEAD"), cancellable = true)
    private void ludicrous$skipIdleDebugDispatch(
        Frustum frustum,
        double camX,
        double camY,
        double camZ,
        float partialTick,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.tick.skipIdleDebugRenderers) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc != null
            && mc.debugEntries != null
            && mc.debugEntries.getCurrentlyEnabledVersion() == this.lastDebugEntriesVersion
            && this.renderers.isEmpty()) {
            LudicrousBootstrap.metrics().recordSkippedIdleDebugDispatch();
            ci.cancel();
        }
    }
}
