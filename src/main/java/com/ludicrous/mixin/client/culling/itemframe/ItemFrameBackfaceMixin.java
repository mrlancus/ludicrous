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
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.culling.cullItemFrameBackfaces) {
            return;
        }
        if (state == null || cameraState == null || cameraState.pos == null
            || state.appearsGlowing() || state.direction == null || state.nameTag != null) {
            return;
        }
        // Held 3D items protrude further from the mounting plane than empty frames or flat maps
        double margin = (!state.item.isEmpty() && state.mapId == null) ? 0.45 : 0.20;
        if (!FaceCullingMath.isViewedFromBehind(
            state.x, state.y, state.z,
            state.direction,
            cameraState.pos.x, cameraState.pos.y, cameraState.pos.z,
            margin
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
        if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, supportX, supportY, supportZ)) {
            return;
        }
        // On 1-block pillars, a camera positioned past the side edge can see protruding 3D frame/item edges;
        // verify the adjacent backing block in the camera's lateral direction is also opaque.
        double dxCam = cameraState.pos.x - state.x;
        double dyCam = cameraState.pos.y - state.y;
        double dzCam = cameraState.pos.z - state.z;
        if (dir.getAxis() != Direction.Axis.X && Math.abs(dxCam) > 0.5) {
            int adjX = supportX + (dxCam > 0.0 ? 1 : -1);
            if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, adjX, supportY, supportZ)) {
                return;
            }
        }
        if (dir.getAxis() != Direction.Axis.Z && Math.abs(dzCam) > 0.5) {
            int adjZ = supportZ + (dzCam > 0.0 ? 1 : -1);
            if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, supportX, supportY, adjZ)) {
                return;
            }
        }
        if (dir.getAxis() != Direction.Axis.Y && Math.abs(dyCam) > 0.5) {
            int adjY = supportY + (dyCam > 0.0 ? 1 : -1);
            if (!AsyncOcclusionManager.isOpaqueFullBlockSafe(mc.level, supportX, adjY, supportZ)) {
                return;
            }
        }
        LudicrousBootstrap.metrics().recordCulledEntity();
        ci.cancel();
    }
}
