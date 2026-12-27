package com.ludicrous.mixin.client.culling.particle;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates {@code new Quaternionf()} per particle per frame inside
 * {@link SingleQuadParticle#extract} by copying into a render-thread scratch quaternion (never
 * aliasing {@code camera.rotation()} directly, and always resetting to identity before custom
 * {@code FacingCameraMode} implementations).
 */
@Mixin(SingleQuadParticle.class)
public abstract class FastSingleQuadParticleMixin {
    @Unique
    private static final Quaternionf LUDICROUS_PARTICLE_ROT = new Quaternionf();

    @Shadow
    protected float roll;
    @Shadow
    protected float oRoll;

    @Shadow
    public abstract SingleQuadParticle.FacingCameraMode getFacingCameraMode();

    @Shadow
    protected abstract void extractRotatedQuad(
        QuadParticleRenderState renderState,
        Camera camera,
        Quaternionf rotation,
        float partialTickTime
    );

    @Inject(method = "extract", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocExtractParticle(
        QuadParticleRenderState renderState,
        Camera camera,
        float partialTickTime,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.particleOcclusionActive) {
            return;
        }
        SingleQuadParticle.FacingCameraMode mode = this.getFacingCameraMode();
        Quaternionf rotation = RenderSystem.isOnRenderThread() ? LUDICROUS_PARTICLE_ROT : new Quaternionf();
        if (mode == SingleQuadParticle.FacingCameraMode.LOOKAT_XYZ) {
            rotation.set(camera.rotation());
        } else {
            rotation.identity();
            mode.setRotation(rotation, camera, partialTickTime);
        }
        if (this.roll != 0.0F) {
            rotation.rotateZ(Mth.lerp(partialTickTime, this.oRoll, this.roll));
        }
        this.extractRotatedQuad(renderState, camera, rotation, partialTickTime);
        ci.cancel();
    }
}
