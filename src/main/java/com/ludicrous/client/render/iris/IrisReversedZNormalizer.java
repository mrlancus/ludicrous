package com.ludicrous.client.render.iris;

import org.joml.Matrix4f;

/**
 * Pure JOML math helper that detects and normalizes reversed-Z perspective projection matrices
 * to standard OpenGL {@code [-1, 1]} forward-Z clip space expected by Iris's
 * {@code BaseClippingPlanes} and {@code AdvancedShadowCullingFrustum} (fixes IrisShaders/Iris#3241
 * on unpatched Minecraft 26.2 Iris builds).
 *
 * <p>Safe and strictly idempotent: if Iris already called {@code MatrixUtils.undoRevZ(...)}
 * (standard OpenGL forward-Z where {@code m32 < 0} and {@code m22 < -0.5}), this method returns
 * {@code false} in two float comparisons without mutating the matrix — zero double-inversion.
 */
public final class IrisReversedZNormalizer {
    private IrisReversedZNormalizer() {
    }

    /**
     * Returns {@code true} if {@code proj} is a reversed-Z right-handed perspective projection matrix
     * (either {@code [1, 0]} zero-to-one reversed-Z or {@code [1, -1]} OpenGL reversed-Z).
     */
    public static boolean isReversedZPerspective(Matrix4f proj) {
        if (proj == null) {
            return false;
        }
        // Perspective matrices in Minecraft/JOML have m23 == -1 and m33 == 0.
        if (Math.abs(proj.m23() + 1.0f) > 1e-3f || Math.abs(proj.m33()) > 1e-3f) {
            return false;
        }
        // Standard OpenGL [-1, 1] forward-Z has m22 < -0.5 and m32 < 0.
        // Reversed-Z (both [1, 0] and [1, -1]) has m32 > 0 and m22 >= 0 (within float epsilon).
        return proj.m32() > 1e-6f && proj.m22() >= -1e-4f;
    }

    /**
     * Normalizes {@code proj} in-place from reversed-Z ({@code [1, 0]} or {@code [1, -1]}) to
     * standard OpenGL {@code [-1, 1]} forward-Z if and only if {@link #isReversedZPerspective(Matrix4f)}
     * returns {@code true}.
     *
     * @return {@code true} if the matrix was reversed-Z and normalized; {@code false} if already standard.
     */
    public static boolean normalizeInPlaceIfReversedZ(Matrix4f proj) {
        if (!isReversedZPerspective(proj)) {
            return false;
        }

        // Distinguish [1, 0] zero-to-one reversed-Z (m22 = n/(f-n) ~ 0.0001..0.2)
        // from [1, -1] standard clip-space reversed-Z (m22 = (f+n)/(f-n) > 1.0).
        boolean zeroToOne = proj.m22() < 0.5f;
        if (zeroToOne) {
            // z'_clip = w_clip - 2 * z_clip  (maps z=w [near] -> -w [-1], z=0 [far] -> +w [+1])
            proj.m02(proj.m03() - 2.0f * proj.m02());
            proj.m12(proj.m13() - 2.0f * proj.m12());
            proj.m22(proj.m23() - 2.0f * proj.m22());
            proj.m32(proj.m33() - 2.0f * proj.m32());
        } else {
            // z'_clip = -z_clip  (maps z=+w [near] -> -w [-1], z=-w [far] -> +w [+1])
            proj.m02(-proj.m02());
            proj.m12(-proj.m12());
            proj.m22(-proj.m22());
            proj.m32(-proj.m32());
        }
        return true;
    }
}
