package com.ludicrous.mixin.client.render.entity;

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
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Eliminates millions of short-lived {@code new Vector3f()} and {@code new Vector2f()} heap
 * allocations per second inside {@link VertexConsumer}'s default matrix-transform methods
 * ({@code addVertex(Matrix4fc)}, {@code addVertexWith2DPose}, {@code putBakedQuad}, and
 * {@code setNormal(PoseStack.Pose)}).
 *
 * <p>Uses pure scalar math (100% thread-safe, zero allocations, Blaze3D-only, bit/ULP-identical
 * to JOML {@code transformPosition} / {@code transformNormal}).
 */
@Mixin(VertexConsumer.class)
public interface ZeroAllocVertexConsumerMixin {
    /**
     * @author Ludicrous
     * @reason Eliminate 5x Vector3f heap allocations per baked item/block quad without changing vertex output.
     */
    @Overwrite
    default void putBakedQuad(PoseStack.Pose pose, BakedQuad quad, QuadInstance instance) {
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
    }

    /**
     * @author Ludicrous
     * @reason Eliminate new Vector3f() allocation on every transformed vertex (text, HUD, entities, items).
     */
    @Overwrite
    default VertexConsumer addVertex(Matrix4fc pose, float x, float y, float z) {
        return ((VertexConsumer) this).addVertex(
            VertexMatrixMath.transformPosX(pose, x, y, z),
            VertexMatrixMath.transformPosY(pose, x, y, z),
            VertexMatrixMath.transformPosZ(pose, x, y, z)
        );
    }

    /**
     * @author Ludicrous
     * @reason Eliminate new Vector2f() allocation on every 2D GUI quad vertex.
     */
    @Overwrite
    default VertexConsumer addVertexWith2DPose(Matrix3x2fc pose, float x, float y) {
        return ((VertexConsumer) this).addVertex(
            VertexMatrixMath.transform2DX(pose, x, y),
            VertexMatrixMath.transform2DY(pose, x, y),
            0.0F
        );
    }

    /**
     * @author Ludicrous
     * @reason Eliminate new Vector3f() allocation on every transformed vertex normal.
     */
    @Overwrite
    default VertexConsumer setNormal(PoseStack.Pose pose, float x, float y, float z) {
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
        return ((VertexConsumer) this).setNormal(nx, ny, nz);
    }
}
