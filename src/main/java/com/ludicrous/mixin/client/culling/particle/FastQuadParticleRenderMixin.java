package com.ludicrous.mixin.client.culling.particle;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.ParticleQuaternionMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates {@code new Quaternionf()} and 4x {@code new Vector3f()} allocations per particle
 * inside {@link QuadParticleRenderState#renderRotatedQuad} AND caches the last quaternion's
 * right/up basis vectors across consecutive particles sharing {@code camera.rotation()} (~95%+
 * of all particles!), cutting quad math down to 6 multiplies + 12 adds + 0 allocations.
 */
@Mixin(QuadParticleRenderState.class)
public final class FastQuadParticleRenderMixin {
    @Unique
    private float ludicrous$lastQx = Float.NaN;
    @Unique
    private float ludicrous$lastQy;
    @Unique
    private float ludicrous$lastQz;
    @Unique
    private float ludicrous$lastQw;
    @Unique
    private float ludicrous$rx;
    @Unique
    private float ludicrous$ry;
    @Unique
    private float ludicrous$rz;
    @Unique
    private float ludicrous$ux;
    @Unique
    private float ludicrous$uy;
    @Unique
    private float ludicrous$uz;

    @Inject(method = "renderRotatedQuad", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastRenderRotatedQuad(
        VertexConsumer builder,
        float x,
        float y,
        float z,
        float xRot,
        float yRot,
        float zRot,
        float wRot,
        float scale,
        float u0,
        float u1,
        float v0,
        float v1,
        int color,
        int lightCoords,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.particleOcclusionActive) {
            return;
        }
        float rx;
        float ry;
        float rz;
        float ux;
        float uy;
        float uz;
        if (xRot == this.ludicrous$lastQx
            && yRot == this.ludicrous$lastQy
            && zRot == this.ludicrous$lastQz
            && wRot == this.ludicrous$lastQw) {
            rx = this.ludicrous$rx;
            ry = this.ludicrous$ry;
            rz = this.ludicrous$rz;
            ux = this.ludicrous$ux;
            uy = this.ludicrous$uy;
            uz = this.ludicrous$uz;
        } else {
            rx = ParticleQuaternionMath.rightX(xRot, yRot, zRot, wRot);
            ry = ParticleQuaternionMath.rightY(xRot, yRot, zRot, wRot);
            rz = ParticleQuaternionMath.rightZ(xRot, yRot, zRot, wRot);
            ux = ParticleQuaternionMath.upX(xRot, yRot, zRot, wRot);
            uy = ParticleQuaternionMath.upY(xRot, yRot, zRot, wRot);
            uz = ParticleQuaternionMath.upZ(xRot, yRot, zRot, wRot);
            this.ludicrous$lastQx = xRot;
            this.ludicrous$lastQy = yRot;
            this.ludicrous$lastQz = zRot;
            this.ludicrous$lastQw = wRot;
            this.ludicrous$rx = rx;
            this.ludicrous$ry = ry;
            this.ludicrous$rz = rz;
            this.ludicrous$ux = ux;
            this.ludicrous$uy = uy;
            this.ludicrous$uz = uz;
        }

        float srx = rx * scale;
        float sry = ry * scale;
        float srz = rz * scale;
        float sux = ux * scale;
        float suy = uy * scale;
        float suz = uz * scale;

        // Exact vanilla vertex order: (+1,-1,u1,v1), (+1,+1,u1,v0), (-1,+1,u0,v0), (-1,-1,u0,v1)
        builder.addVertex(x + srx - sux, y + sry - suy, z + srz - suz).setUv(u1, v1).setColor(color).setLight(lightCoords);
        builder.addVertex(x + srx + sux, y + sry + suy, z + srz + suz).setUv(u1, v0).setColor(color).setLight(lightCoords);
        builder.addVertex(x - srx + sux, y - sry + suy, z - srz + suz).setUv(u0, v0).setColor(color).setLight(lightCoords);
        builder.addVertex(x - srx - sux, y - sry - suy, z - srz - suz).setUv(u0, v1).setColor(color).setLight(lightCoords);
        ci.cancel();
    }
}
