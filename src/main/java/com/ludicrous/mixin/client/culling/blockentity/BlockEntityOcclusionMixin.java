package com.ludicrous.mixin.client.culling.blockentity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.compat.IrisBridge;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips extracting render state for chests, signs, banners, and skulls hidden behind solid walls
 * using Ludicrous's async 3D DDA occlusion cache.
 *
 * <p>Injects right before {@code createRenderState()} (AFTER {@code getRenderer != null} and
 * {@code shouldRender}) so non-rendered block entities (furnaces, hoppers, barrels) and far-away
 * block entities never touch the occlusion cache. Also refreshes the per-frame occlusion camera
 * snapshot once per frame in {@code prepare(Vec3)} (skipping Iris shadow passes). Auto-yields if
 * EntityCulling is installed.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public final class BlockEntityOcclusionMixin {
    @Shadow
    private Vec3 cameraPos;

    @Inject(method = "prepare", at = @At("TAIL"))
    private void ludicrous$beginOcclusionFrame(Vec3 cameraPos, CallbackInfo ci) {
        if (cameraPos != null && !IrisBridge.isShadowPassActive()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc != null && mc.level != null) {
                AsyncOcclusionManager.beginFrame(mc.level, cameraPos.x, cameraPos.y, cameraPos.z);
            }
        }
    }

    @Inject(
        method = "tryExtractRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;createRenderState()Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"
        ),
        cancellable = true
    )
    private <E extends BlockEntity, S extends BlockEntityRenderState> void ludicrous$cullOccludedBlockEntity(
        E blockEntity,
        float partialTick,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
        boolean shouldRenderOffScreen,
        CallbackInfoReturnable<S> cir
    ) {
        if (shouldRenderOffScreen || IrisBridge.isShadowPassActive()) {
            return;
        }
        if (AsyncOcclusionManager.isBlockEntityOccluded(blockEntity, this.cameraPos)) {
            LudicrousBootstrap.metrics().recordCulledBlockEntity();
            cir.setReturnValue(null);
        }
    }
}
