package com.ludicrous.mixin.client.tick.lightmap;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.tick.LightmapCacheState;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.renderer.Lightmap;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Dirty-flag lightmap cache for Minecraft 26.2's Blaze3D {@link Lightmap} pass.
 * Skips redundant UBO mapping, shader draw calls, and ring-buffer rotations when all
 * 10 lighting uniform inputs are effectively unchanged. Zero raw OpenGL calls.
 */
@Mixin(Lightmap.class)
public final class LightmapCacheMixin {
    @Unique
    private final LightmapCacheState ludicrous$cacheState = new LightmapCacheState();

    @Unique
    private int ludicrous$lastReloadEpoch = -1;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void ludicrous$skipRedundantLightmapRender(LightmapRenderState state, CallbackInfo ci) {
        if (state == null || !state.needsUpdate) {
            return;
        }

        int reloadEpoch = LudicrousBootstrap.fontReloadEpoch();
        if (reloadEpoch != this.ludicrous$lastReloadEpoch) {
            this.ludicrous$cacheState.invalidate();
            this.ludicrous$lastReloadEpoch = reloadEpoch;
        }

        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.tick.lightmapCaching) {
            ludicrous$cacheState.invalidate();
            LudicrousBootstrap.metrics().recordPerformedLightmapUpdate();
            return;
        }

        boolean skip = ludicrous$cacheState.shouldSkipRender(
            state.blockFactor,
            state.skyFactor,
            state.brightness,
            state.darknessEffectScale,
            state.nightVisionEffectIntensity,
            state.bossOverlayWorldDarkening,
            state.blockLightTint,
            state.skyLightColor,
            state.ambientColor,
            state.nightVisionColor
        );

        if (skip) {
            LudicrousBootstrap.metrics().recordSkippedLightmapUpdate();
            ci.cancel();
        } else {
            LudicrousBootstrap.metrics().recordPerformedLightmapUpdate();
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void ludicrous$invalidateOnClose(CallbackInfo ci) {
        ludicrous$cacheState.invalidate();
    }
}
