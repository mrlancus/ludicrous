package com.ludicrous.client.render;

/**
 * Pure-scalar quaternion basis rotation math for billboard quad particles.
 *
 * <p>Rotating {@code (1, 0, 0)} and {@code (0, 1, 0)} by quaternion {@code (qx, qy, qz, qw)} yields
 * the two quad basis vectors {@code right = (rx, ry, rz)} and {@code up = (ux, uy, uz)}. The 4
 * corners {@code (+1,-1), (+1,+1), (-1,+1), (-1,-1)} then become simple additions/subtractions of
 * {@code right * scale} and {@code up * scale} — ~4x fewer FLOPs and ZERO heap allocations vs
 * vanilla's {@code new Quaternionf()} + 4x {@code new Vector3f().rotate(q)}!
 */
public final class ParticleQuaternionMath {
    private ParticleQuaternionMath() {
    }

    /** Right basis vector X component: rotate(q, (1, 0, 0)).x = 1 - 2*(qy^2 + qz^2) (generalized for unnormalized q). */
    public static float rightX(float qx, float qy, float qz, float qw) {
        return qw * qw + qx * qx - qy * qy - qz * qz;
    }

    /** Right basis vector Y component: rotate(q, (1, 0, 0)).y = 2*(qx*qy + qw*qz). */
    public static float rightY(float qx, float qy, float qz, float qw) {
        return 2.0F * (qx * qy + qw * qz);
    }

    /** Right basis vector Z component: rotate(q, (1, 0, 0)).z = 2*(qx*qz - qw*qy). */
    public static float rightZ(float qx, float qy, float qz, float qw) {
        return 2.0F * (qx * qz - qw * qy);
    }

    /** Up basis vector X component: rotate(q, (0, 1, 0)).x = 2*(qx*qy - qw*qz). */
    public static float upX(float qx, float qy, float qz, float qw) {
        return 2.0F * (qx * qy - qw * qz);
    }

    /** Up basis vector Y component: rotate(q, (0, 1, 0)).y = qw^2 - qx^2 + qy^2 - qz^2. */
    public static float upY(float qx, float qy, float qz, float qw) {
        return qw * qw - qx * qx + qy * qy - qz * qz;
    }

    /** Up basis vector Z component: rotate(q, (0, 1, 0)).z = 2*(qy*qz + qw*qx). */
    public static float upZ(float qx, float qy, float qz, float qw) {
        return 2.0F * (qy * qz + qw * qx);
    }
}
