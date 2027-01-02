package com.ludicrous.mixin.client.culling.occlusion;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.compat.IrisBridge;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Integrates Ludicrous's off-thread 3D DDA occlusion culler with {@link EntityRenderDispatcher#shouldRender}.
 * Auto-yields if EntityCulling is installed, and automatically bypasses camera-space occlusion during
 * Iris shadow passes so occluded entities casting shadows into view are never clipped.
 */
@Mixin(EntityRenderDispatcher.class)
public final class EntityOcclusionMixin {
    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true)
    private <E extends Entity> void ludicrous$cullOccludedEntity(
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
        if (!cir.getReturnValueZ() || IrisBridge.isShadowPassActive()) {
            return;
        }
        if (AsyncOcclusionManager.isEntityOccluded(entity, camX, camY, camZ)) {
            LudicrousBootstrap.metrics().recordCulledEntity();
            cir.setReturnValue(false);
        }
    }
}
