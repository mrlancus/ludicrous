package com.ludicrous.client.render;

import org.joml.Matrix3f;
import org.joml.Matrix3fc;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4fc;

/**
 * Pure-scalar, zero-allocation, thread-safe JOML matrix transformation helpers matching
 * {@link Matrix4fc#transformPosition}, {@link Matrix3x2fc#transformPosition}, and
 * {@link Matrix3fc#transform} without allocating {@code Vector3f} or {@code Vector2f} objects.
 */
public final class VertexMatrixMath {
    private VertexMatrixMath() {
    }

    public static float transformPosX(Matrix4fc m, float x, float y, float z) {
        return Math.fma(m.m00(), x, Math.fma(m.m10(), y, Math.fma(m.m20(), z, m.m30())));
    }

    public static float transformPosY(Matrix4fc m, float x, float y, float z) {
        return Math.fma(m.m01(), x, Math.fma(m.m11(), y, Math.fma(m.m21(), z, m.m31())));
    }

    public static float transformPosZ(Matrix4fc m, float x, float y, float z) {
        return Math.fma(m.m02(), x, Math.fma(m.m12(), y, Math.fma(m.m22(), z, m.m32())));
    }

    public static float transform2DX(Matrix3x2fc m, float x, float y) {
        return Math.fma(m.m00(), x, Math.fma(m.m10(), y, m.m20()));
    }

    public static float transform2DY(Matrix3x2fc m, float x, float y) {
        return Math.fma(m.m01(), x, Math.fma(m.m11(), y, m.m21()));
    }

    public static float transformNormalX(Matrix3f m, float x, float y, float z) {
        return Math.fma(m.m00(), x, Math.fma(m.m10(), y, m.m20() * z));
    }

    public static float transformNormalY(Matrix3f m, float x, float y, float z) {
        return Math.fma(m.m01(), x, Math.fma(m.m11(), y, m.m21() * z));
    }

    public static float transformNormalZ(Matrix3f m, float x, float y, float z) {
        return Math.fma(m.m02(), x, Math.fma(m.m12(), y, m.m22() * z));
    }

    /**
     * Inverse length helper matching JOML {@code Vector3f#normalize()} ({@code 1.0f / sqrt(x^2+y^2+z^2)}).
     */
    public static float invLength(float x, float y, float z) {
        return 1.0F / (float) Math.sqrt(Math.fma(x, x, Math.fma(y, y, z * z)));
    }
}
