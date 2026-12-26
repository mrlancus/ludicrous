package com.ludicrous.mixin.client.culling.itemframe;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import com.ludicrous.client.culling.FaceCullingMath;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemFrameRenderer;
import net.minecraft.client.renderer.entity.state.ItemFrameRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips submitting wall-mounted item frames viewed strictly from behind their mounting plane,
 * ONLY when mounted flush against an opaque solid block (preserving glass/barrier/fence item
 * frames for 100% vanilla parity, Audit H5). Auto-yields if MoreCulling is installed.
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

        // Verify the supporting block immediately behind the item frame is an opaque solid cube (Audit H5)
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return;
        }
        Direction dir = state.direction;
        int supportX = Mth.floor(state.x - dir.getStepX() * 0.5);
        int supportY = Mth.floor(state.y - dir.getStepY() * 0.5);
        int supportZ = Mth.floor(state.z - dir.getStepZ() * 0.5);
        if (AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, supportX, supportY, supportZ)) {
            LudicrousBootstrap.metrics().recordCulledEntity();
            ci.cancel();
        }
    }
}
