package com.ludicrous.mixin.client.culling.itemframe;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.FaceCullingMath;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips submitting wall-mounted item frames viewed strictly from behind their mounting plane.
 * Auto-yields if MoreCulling is installed.
 */
@Mixin(ItemFrameRenderer.class)
public final class ItemFrameBackfaceMixin {
    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/ItemFrameRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$cullBackfacingItemFrame(
        ItemFrameRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.culling.cullItemFrameBackfaces) {
            return;
        }
        if (state == null || cameraState == null || cameraState.pos == null || state.appearsGlowing()) {
            return;
        }
        if (FaceCullingMath.isViewedFromBehind(
            state.x, state.y, state.z,
            state.direction,
            cameraState.pos.x, cameraState.pos.y, cameraState.pos.z
        )) {
            LudicrousBootstrap.metrics().recordCulledEntity();
            ci.cancel();
        }
    }
}
