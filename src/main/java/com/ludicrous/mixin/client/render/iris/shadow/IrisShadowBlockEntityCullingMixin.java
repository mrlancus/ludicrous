package com.ludicrous.mixin.client.render.iris.shadow;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.compat.IrisBridge;
import com.ludicrous.client.render.iris.IrisShadowCuller;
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
 * Applies shader-safe shadow-pass block-entity culling during Iris shadow passes while preserving
 * all light-emitting block entities ({@code lightEmission > 0}) for Photon LPV colored lighting.
 * Only loaded by {@code LudicrousMixinPlugin} when Iris is installed.
 */
@Mixin(BlockEntityRenderDispatcher.class)
public final class IrisShadowBlockEntityCullingMixin {
    @Shadow
    private Vec3 cameraPos;

    @Inject(
        method = "tryExtractRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderer;createRenderState()Lnet/minecraft/client/renderer/blockentity/state/BlockEntityRenderState;"
        ),
        cancellable = true
    )
    private <E extends BlockEntity, S extends BlockEntityRenderState> void ludicrous$cullShadowPassBlockEntity(
        E blockEntity,
        float partialTick,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
        boolean shouldRenderOffScreen,
        CallbackInfoReturnable<S> cir
    ) {
        if (shouldRenderOffScreen || !LudicrousBootstrap.irisShadowPassCullingActive) {
            return;
        }
        if (!IrisBridge.isShadowPassActive()) {
            return;
        }
        if (IrisShadowCuller.shouldCullBlockEntityInShadowPass(blockEntity, this.cameraPos)) {
            LudicrousBootstrap.metrics().recordShadowPassCulledBlockEntity();
            cir.setReturnValue(null);
        }
    }
}
