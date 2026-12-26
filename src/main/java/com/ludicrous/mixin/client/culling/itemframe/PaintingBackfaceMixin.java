package com.ludicrous.mixin.client.culling.itemframe;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import com.ludicrous.client.culling.FaceCullingMath;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.PaintingRenderer;
import net.minecraft.client.renderer.entity.state.PaintingRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips submitting wall-mounted paintings viewed strictly from behind their mounting plane,
 * ONLY when mounted flush against an opaque solid block (preserving paintings on glass/fences/barriers
 * for 100% vanilla parity, Audit H5). Auto-yields if MoreCulling is installed.
 */
@Mixin(PaintingRenderer.class)
public final class PaintingBackfaceMixin {
    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/PaintingRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$cullBackfacingPainting(
        PaintingRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.culling.cullItemFrameBackfaces) {
            return;
        }
        if (state == null || cameraState == null || cameraState.pos == null || state.appearsGlowing() || state.direction == null) {
            return;
        }
        if (!FaceCullingMath.isViewedFromBehind(
            state.x, state.y, state.z,
            state.direction,
            cameraState.pos.x, cameraState.pos.y, cameraState.pos.z
        )) {
            return;
        }

        // Only cull when the backing wall behind the painting center (and corners for multi-block paintings) is opaque solid (Audit H5)
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return;
        }
        Direction dir = state.direction;
        int supportX = Mth.floor(state.x - dir.getStepX() * 0.5);
        int supportY = Mth.floor(state.y - dir.getStepY() * 0.5);
        int supportZ = Mth.floor(state.z - dir.getStepZ() * 0.5);
        if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, supportX, supportY, supportZ)) {
            return;
        }
        // Conservative check for multi-block paintings (>1x1): verify both extreme corners behind the painting
        if (state.variant != null && (state.variant.width() > 1 || state.variant.height() > 1)) {
            double halfW = state.variant.width() * 0.5 - 0.1;
            double halfH = state.variant.height() * 0.5 - 0.1;
            Direction right = dir.getCounterClockWise();
            int rx = right.getStepX();
            int rz = right.getStepZ();
            int bx1 = Mth.floor(state.x - dir.getStepX() * 0.5 + rx * halfW);
            int bz1 = Mth.floor(state.z - dir.getStepZ() * 0.5 + rz * halfW);
            int bx2 = Mth.floor(state.x - dir.getStepX() * 0.5 - rx * halfW);
            int bz2 = Mth.floor(state.z - dir.getStepZ() * 0.5 - rz * halfW);
            int byLow = Mth.floor(state.y - halfH);
            int byHigh = Mth.floor(state.y + halfH);
            if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, bx1, byLow, bz1)
                || !AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, bx2, byLow, bz2)
                || !AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, bx1, byHigh, bz1)
                || !AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, bx2, byHigh, bz2)) {
                return;
            }
        }
        LudicrousBootstrap.metrics().recordCulledEntity();
        ci.cancel();
    }
}
