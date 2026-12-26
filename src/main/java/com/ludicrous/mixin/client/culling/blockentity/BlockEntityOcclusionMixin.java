package com.ludicrous.mixin.client.culling.blockentity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Skips extracting render state for chests, signs, banners, and skulls hidden behind solid walls
 * using Ludicrous's async 3D DDA occlusion cache. Auto-yields if EntityCulling is installed.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public final class BlockEntityOcclusionMixin {
    @Shadow
    private Vec3 cameraPos;

    @Inject(method = "tryExtractRenderState", at = @At("HEAD"), cancellable = true)
    private <E extends BlockEntity, S extends BlockEntityRenderState> void ludicrous$cullOccludedBlockEntity(
        E blockEntity,
        float partialTick,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
        boolean shouldRenderOffScreen,
        CallbackInfoReturnable<S> cir
    ) {
        if (shouldRenderOffScreen) {
            return;
        }
        if (AsyncOcclusionManager.isBlockEntityOccluded(blockEntity, this.cameraPos)) {
            LudicrousBootstrap.metrics().recordCulledBlockEntity();
            cir.setReturnValue(null);
        }
    }
}
