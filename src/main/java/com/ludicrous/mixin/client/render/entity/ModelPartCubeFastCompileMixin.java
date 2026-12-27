package com.ludicrous.mixin.client.render.entity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.PoseNormalView;
import com.ludicrous.client.render.VertexMatrixMath;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Pure-scalar zero-allocation {@link ModelPart.Cube#compile} eliminating {@code new Vector3f()}
 * on every rendered entity/player/chest/skull cube every frame.
 */
@Mixin(ModelPart.Cube.class)
public final class ModelPartCubeFastCompileMixin {
    @Shadow
    @Final
    public ModelPart.Polygon[] polygons;

    @Inject(method = "compile", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocCompileCube(
        PoseStack.Pose pose,
        VertexConsumer builder,
        int lightCoords,
        int overlayCoords,
        int color,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        Matrix4f matrix = pose.pose();
        Matrix3f normalMat = pose.normal();
        boolean trustedNormals = ((PoseNormalView) (Object) pose).ludicrous$hasTrustedNormals();

        for (ModelPart.Polygon polygon : this.polygons) {
            Vector3fc pNorm = polygon.normal();
            float nx = VertexMatrixMath.transformNormalX(normalMat, pNorm.x(), pNorm.y(), pNorm.z());
            float ny = VertexMatrixMath.transformNormalY(normalMat, pNorm.x(), pNorm.y(), pNorm.z());
            float nz = VertexMatrixMath.transformNormalZ(normalMat, pNorm.x(), pNorm.y(), pNorm.z());
            if (!trustedNormals) {
                float invLen = VertexMatrixMath.invLength(nx, ny, nz);
                nx *= invLen;
                ny *= invLen;
                nz *= invLen;
            }

            for (ModelPart.Vertex vertex : polygon.vertices()) {
                float wx = vertex.worldX();
                float wy = vertex.worldY();
                float wz = vertex.worldZ();
                float tx = VertexMatrixMath.transformPosX(matrix, wx, wy, wz);
                float ty = VertexMatrixMath.transformPosY(matrix, wx, wy, wz);
                float tz = VertexMatrixMath.transformPosZ(matrix, wx, wy, wz);
                builder.addVertex(tx, ty, tz, color, vertex.u(), vertex.v(), overlayCoords, lightCoords, nx, ny, nz);
            }
        }
        ci.cancel();
    }
}
