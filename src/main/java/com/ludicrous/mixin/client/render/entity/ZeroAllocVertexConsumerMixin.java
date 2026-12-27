package com.ludicrous.mixin.client.render.entity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.PoseNormalView;
import com.ludicrous.client.render.VertexMatrixMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Matrix3x2fc;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates millions of short-lived {@code new Vector3f()} and {@code new Vector2f()} heap
 * allocations per second inside {@link VertexConsumer}'s default matrix-transform methods
 * ({@code addVertex(Matrix4fc)}, {@code addVertexWith2DPose}, {@code putBakedQuad}, and
 * {@code setNormal(PoseStack.Pose)}).
 *
 * <p>Uses cancellable {@code @Inject(HEAD)} handlers gated on {@link LudicrousBootstrap#entityShadowFastPathActive}
 * instead of {@code @Overwrite} so F9 live toggling works cleanly and other mods injecting into
 * {@link VertexConsumer} never conflict. Pure scalar math (100% thread-safe, zero allocations,
 * Blaze3D-only, bit/ULP-identical to JOML).
 */
@Mixin(VertexConsumer.class)
public interface ZeroAllocVertexConsumerMixin {
    @Inject(method = "putBakedQuad", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocPutBakedQuad(
        PoseStack.Pose pose,
        BakedQuad quad,
        QuadInstance instance,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        VertexConsumer self = (VertexConsumer) this;
        Matrix4f matrix = pose.pose();
        Vector3fc normalVec = quad.direction().getUnitVec3f();
        Matrix3f normalMat = pose.normal();
        float nx = VertexMatrixMath.transformNormalX(normalMat, normalVec.x(), normalVec.y(), normalVec.z());
        float ny = VertexMatrixMath.transformNormalY(normalMat, normalVec.x(), normalVec.y(), normalVec.z());
        float nz = VertexMatrixMath.transformNormalZ(normalMat, normalVec.x(), normalVec.y(), normalVec.z());
        if (!((PoseNormalView) (Object) pose).ludicrous$hasTrustedNormals()) {
            float invLen = VertexMatrixMath.invLength(nx, ny, nz);
            nx *= invLen;
            ny *= invLen;
            nz *= invLen;
        }

        int lightEmission = quad.materialInfo().lightEmission();
        int overlay = instance.overlayCoords();

        for (int vertex = 0; vertex < 4; vertex++) {
            Vector3fc position = quad.position(vertex);
            float px = position.x();
            float py = position.y();
            float pz = position.z();
            float tx = VertexMatrixMath.transformPosX(matrix, px, py, pz);
            float ty = VertexMatrixMath.transformPosY(matrix, px, py, pz);
            float tz = VertexMatrixMath.transformPosZ(matrix, px, py, pz);

            long packedUv = quad.packedUV(vertex);
            int vertexColor = instance.getColor(vertex);
            int light = instance.getLightCoordsWithEmission(vertex, lightEmission);
            float u = UVPair.unpackU(packedUv);
            float v = UVPair.unpackV(packedUv);
            self.addVertex(tx, ty, tz, vertexColor, u, v, overlay, light, nx, ny, nz);
        }
        ci.cancel();
    }

    @Inject(
        method = "addVertex(Lorg/joml/Matrix4fc;FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$zeroAllocAddVertexMatrix4fc(
        Matrix4fc pose,
        float x,
        float y,
        float z,
        CallbackInfoReturnable<VertexConsumer> cir
    ) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        cir.setReturnValue(((VertexConsumer) this).addVertex(
            VertexMatrixMath.transformPosX(pose, x, y, z),
            VertexMatrixMath.transformPosY(pose, x, y, z),
            VertexMatrixMath.transformPosZ(pose, x, y, z)
        ));
    }

    @Inject(
        method = "addVertexWith2DPose(Lorg/joml/Matrix3x2fc;FF)Lcom/mojang/blaze3d/vertex/VertexConsumer;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$zeroAllocAddVertexWith2DPose(
        Matrix3x2fc pose,
        float x,
        float y,
        CallbackInfoReturnable<VertexConsumer> cir
    ) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        cir.setReturnValue(((VertexConsumer) this).addVertex(
            VertexMatrixMath.transform2DX(pose, x, y),
            VertexMatrixMath.transform2DY(pose, x, y),
            0.0F
        ));
    }

    @Inject(
        method = "setNormal(Lcom/mojang/blaze3d/vertex/PoseStack$Pose;FFF)Lcom/mojang/blaze3d/vertex/VertexConsumer;",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$zeroAllocSetNormalPose(
        PoseStack.Pose pose,
        float x,
        float y,
        float z,
        CallbackInfoReturnable<VertexConsumer> cir
    ) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        Matrix3f normalMat = pose.normal();
        float nx = VertexMatrixMath.transformNormalX(normalMat, x, y, z);
        float ny = VertexMatrixMath.transformNormalY(normalMat, x, y, z);
        float nz = VertexMatrixMath.transformNormalZ(normalMat, x, y, z);
        if (!((PoseNormalView) (Object) pose).ludicrous$hasTrustedNormals()) {
            float invLen = VertexMatrixMath.invLength(nx, ny, nz);
            nx *= invLen;
            ny *= invLen;
            nz *= invLen;
        }
        cir.setReturnValue(((VertexConsumer) this).setNormal(nx, ny, nz));
    }
}
