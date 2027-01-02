package com.ludicrous.mixin.client.culling.particle;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.compat.IrisBridge;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.QuadParticleGroup;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Extends Minecraft 26.2/26.3's particle frustum check in {@link QuadParticleGroup#extractRenderState}
 * with fast wall-occlusion culling so particles hidden behind solid blocks skip quad extraction.
 * Auto-yields if Particle Core is installed.
 */
@Mixin(QuadParticleGroup.class)
public final class ParticleOcclusionMixin {
    @Inject(method = "extractRenderState", at = @At("HEAD"))
    private void ludicrous$ensureOcclusionFrame(
        Frustum frustum,
        Camera camera,
        float partialTick,
        CallbackInfoReturnable<ParticleGroupRenderState> cir
    ) {
        if (LudicrousBootstrap.particleOcclusionActive && camera != null && !IrisBridge.isShadowPassActive()) {
            Vec3 camPos = camera.position();
            AsyncOcclusionManager.ensureFrameUpdated(camPos.x, camPos.y, camPos.z);
        }
    }

    @Redirect(
        method = "extractRenderState",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/culling/Frustum;pointInFrustum(DDD)Z"
        )
    )
    private boolean ludicrous$checkParticleFrustumAndOcclusion(
        Frustum frustum,
        double x,
        double y,
        double z,
        Frustum ignoredFrustum,
        Camera camera,
        float partialTick
    ) {
        if (!frustum.pointInFrustum(x, y, z)) {
            return false;
        }
        if (LudicrousBootstrap.particleOcclusionActive && camera != null) {
            Vec3 camPos = camera.position();
            if (AsyncOcclusionManager.isParticleOccluded(x, y, z, camPos.x, camPos.y, camPos.z)) {
                LudicrousBootstrap.metrics().recordCulledParticle();
                return false;
            }
        }
        return true;
    }
}
