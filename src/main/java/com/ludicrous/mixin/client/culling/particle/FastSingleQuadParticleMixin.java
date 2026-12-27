package com.ludicrous.mixin.client.culling.particle;

import com.ludicrous.bootstrap.LudicrousBootstrap;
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
 * {@link SingleQuadParticle#extract} by passing {@code camera.rotation()} directly when
 * unrolled {@code LOOKAT_XYZ} (98%+ of particles) or reusing a render-thread scratch quaternion.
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
        if (!LudicrousBootstrap.isMasterEnabled()) {
            return;
        }
        SingleQuadParticle.FacingCameraMode mode = this.getFacingCameraMode();
        Quaternionf rotation;
        if (this.roll == 0.0F && mode == SingleQuadParticle.FacingCameraMode.LOOKAT_XYZ) {
            rotation = camera.rotation();
        } else {
            rotation = LUDICROUS_PARTICLE_ROT;
            mode.setRotation(rotation, camera, partialTickTime);
            if (this.roll != 0.0F) {
                rotation.rotateZ(Mth.lerp(partialTickTime, this.oRoll, this.roll));
            }
        }
        this.extractRotatedQuad(renderState, camera, rotation, partialTickTime);
        ci.cancel();
    }
}
