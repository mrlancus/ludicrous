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
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.culling.cullItemFrameBackfaces) {
            return;
        }
        if (state == null || cameraState == null || cameraState.pos == null
            || state.appearsGlowing() || state.direction == null || state.nameTag != null) {
            return;
        }
        if (!FaceCullingMath.isViewedFromBehind(
            state.x, state.y, state.z,
            state.direction,
            cameraState.pos.x, cameraState.pos.y, cameraState.pos.z,
            0.25
        )) {
            return;
        }

        // Only cull when EVERY backing block behind the painting is opaque solid (prevents culling
        // paintings covering secret doorways / openings in the middle of multi-block paintings).
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return;
        }
        Direction dir = state.direction;
        int width = state.variant != null ? Math.max(1, state.variant.width()) : 1;
        int height = state.variant != null ? Math.max(1, state.variant.height()) : 1;
        double backX = state.x - dir.getStepX() * 0.5;
        double backZ = state.z - dir.getStepZ() * 0.5;

        if (width == 1 && height == 1) {
            if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(
                mc.level, Mth.floor(backX), Mth.floor(state.y), Mth.floor(backZ)
            )) {
                return;
            }
        } else {
            Direction right = dir.getCounterClockWise();
            int rx = right.getStepX();
            int rz = right.getStepZ();
            double startW = -width * 0.5 + 0.5;
            double startH = -height * 0.5 + 0.5;
            for (int w = 0; w < width; w++) {
                double offsetW = startW + w;
                int bx = Mth.floor(backX + rx * offsetW);
                int bz = Mth.floor(backZ + rz * offsetW);
                for (int h = 0; h < height; h++) {
                    int by = Mth.floor(state.y + startH + h);
                    if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, bx, by, bz)) {
                        return;
                    }
                }
            }
        }
        LudicrousBootstrap.metrics().recordCulledEntity();
        ci.cancel();
    }
}
