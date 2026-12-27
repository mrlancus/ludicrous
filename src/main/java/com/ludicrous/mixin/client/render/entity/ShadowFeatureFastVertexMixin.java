package com.ludicrous.mixin.client.render.entity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.VertexMatrixMath;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.feature.ShadowFeatureRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates 4x {@code new Vector3f()} allocations per shadow piece in
 * {@link ShadowFeatureRenderer#shadowVertex} using pure-scalar JOML matrix math.
 */
@Mixin(ShadowFeatureRenderer.class)
public final class ShadowFeatureFastVertexMixin {
    @Inject(method = "shadowVertex", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$zeroAllocShadowVertex(
        Matrix4fc pose,
        VertexConsumer buffer,
        int color,
        float x,
        float y,
        float z,
        float u,
        float v,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        buffer.addVertex(
            VertexMatrixMath.transformPosX(pose, x, y, z),
            VertexMatrixMath.transformPosY(pose, x, y, z),
            VertexMatrixMath.transformPosZ(pose, x, y, z),
            color, u, v, OverlayTexture.NO_OVERLAY, 15728880, 0.0F, 1.0F, 0.0F
        );
        ci.cancel();
    }
}
