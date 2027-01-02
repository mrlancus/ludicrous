package com.ludicrous.client.render.iris;

import org.joml.Matrix4f;
import org.joml.Vector4f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IrisReversedZNormalizerTest {
    private static final float FOV = (float) Math.toRadians(70.0);
    private static final float ASPECT = 16.0f / 9.0f;
    private static final float NEAR = 0.05f;
    private static final float FAR = 512.0f;

    @Test
    void normalizesZeroToOneReversedZProjectionToStandardOpenGlForwardZ() {
        // Minecraft 26.2 zero-to-one reversed-Z: setPerspective(fov, aspect, zFar, zNear, true)
        Matrix4f revZeroToOne = new Matrix4f().setPerspective(FOV, ASPECT, FAR, NEAR, true);
        Matrix4f expectedStandard = new Matrix4f().setPerspective(FOV, ASPECT, NEAR, FAR, false);

        assertTrue(IrisReversedZNormalizer.isReversedZPerspective(revZeroToOne));
        assertTrue(IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(revZeroToOne));

        // Verify near and far clip-space NDC mapping matches standard OpenGL [-1, +1]
        Vector4f nearPt = new Vector4f(0f, 0f, -NEAR, 1f).mul(revZeroToOne);
        Vector4f farPt = new Vector4f(0f, 0f, -FAR, 1f).mul(revZeroToOne);
        assertEquals(-1.0f, nearPt.z / nearPt.w, 1e-4f);
        assertEquals(1.0f, farPt.z / farPt.w, 1e-4f);

        assertEquals(expectedStandard.m22(), revZeroToOne.m22(), 1e-4f);
        assertEquals(expectedStandard.m32(), revZeroToOne.m32(), 1e-4f);

        // Must be strictly idempotent on subsequent calls (zero double-inversion)
        assertFalse(IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(revZeroToOne));
    }

    @Test
    void normalizesMinusOneToOneReversedZProjectionToStandardOpenGlForwardZ() {
        // Minecraft 26.2 OpenGL [-1, 1] reversed-Z: setPerspective(fov, aspect, zFar, zNear, false)
        Matrix4f revOpenGl = new Matrix4f().setPerspective(FOV, ASPECT, FAR, NEAR, false);
        Matrix4f expectedStandard = new Matrix4f().setPerspective(FOV, ASPECT, NEAR, FAR, false);

        assertTrue(IrisReversedZNormalizer.isReversedZPerspective(revOpenGl));
        assertTrue(IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(revOpenGl));

        assertEquals(expectedStandard.m22(), revOpenGl.m22(), 1e-4f);
        assertEquals(expectedStandard.m32(), revOpenGl.m32(), 1e-4f);
        assertFalse(IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(revOpenGl));
    }

    @Test
    void leavesAlreadyNormalizedStandardOpenGlProjectionUntouched() {
        Matrix4f standard = new Matrix4f().setPerspective(FOV, ASPECT, NEAR, FAR, false);
        Matrix4f snapshot = new Matrix4f(standard);

        assertFalse(IrisReversedZNormalizer.isReversedZPerspective(standard));
        assertFalse(IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(standard));
        assertEquals(snapshot, standard);
    }

    @Test
    void leavesOrthographicMatrixUntouched() {
        Matrix4f ortho = new Matrix4f().setOrtho(-128f, 128f, -128f, 128f, -256f, 256f);
        Matrix4f snapshot = new Matrix4f(ortho);

        assertFalse(IrisReversedZNormalizer.isReversedZPerspective(ortho));
        assertFalse(IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(ortho));
        assertEquals(snapshot, ortho);
    }
}
