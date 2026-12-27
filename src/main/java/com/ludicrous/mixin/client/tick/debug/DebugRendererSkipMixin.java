package com.ludicrous.mixin.client.tick.debug;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.debug.ChunkCullingDebugRenderer;
import net.minecraft.client.renderer.debug.DebugRenderer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Short-circuits {@link DebugRenderer#emitGizmos} when no active debug renderers need to draw
 * (including when only vanilla's unconditionally-added {@link ChunkCullingDebugRenderer} is present
 * with chunk section debug entries disabled and no captured frustum), eliminating per-frame
 * {@code DebugValueAccess} and iterator overhead during normal gameplay.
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
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.tick.skipIdleDebugRenderers) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null
            || mc.debugEntries == null
            || mc.debugEntries.getCurrentlyEnabledVersion() != this.lastDebugEntriesVersion) {
            return;
        }

        int count = this.renderers.size();
        boolean idle = (count == 0)
            || (count == 1
                && this.renderers.get(0) instanceof ChunkCullingDebugRenderer
                && !mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_SECTION_PATHS)
                && !mc.debugEntries.isCurrentlyEnabled(DebugScreenEntries.CHUNK_SECTION_VISIBILITY)
                && mc.gameRenderer != null
                && mc.gameRenderer.mainCamera().getCapturedFrustum() == null);
        if (idle) {
            LudicrousBootstrap.metrics().recordSkippedIdleDebugDispatch();
            ci.cancel();
        }
    }
}
