package com.ludicrous.mixin.client.render.iris.shadow;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.compat.IrisBridge;
import com.ludicrous.client.render.iris.IrisShadowCuller;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies shader-safe shadow-pass entity culling during Iris shadow passes.
 * Only loaded by {@code LudicrousMixinPlugin} when Iris is installed.
 */
@Mixin(EntityRenderDispatcher.class)
public final class IrisShadowEntityCullingMixin {
    @Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
    private <E extends Entity> void ludicrous$cullShadowPassEntity(
        E entity,
        Frustum frustum,
        double camX,
        double camY,
        double camZ,
        //? if >=26.3 {
        /*float partialTick,*/
        //?}
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!LudicrousBootstrap.irisShadowPassCullingActive) {
            return;
        }
        if (!IrisBridge.isShadowPassActive()) {
            return;
        }
        if (IrisShadowCuller.shouldCullEntityInShadowPass(entity, camX, camY, camZ)) {
            LudicrousBootstrap.metrics().recordShadowPassCulledEntity();
            cir.setReturnValue(false);
        }
    }
}
