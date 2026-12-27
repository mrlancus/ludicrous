package com.ludicrous.client.render;

import it.unimi.dsi.fastutil.longs.LongAVLTreeSet;
import net.minecraft.core.SectionPos;
import org.joml.Matrix3f;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exhaustive parity tests for our zero-allocation scalar matrix math ({@link VertexMatrixMath}),
 * quaternion billboard basis math ({@link ParticleQuaternionMath}), and unsigned
 * {@code SectionPos.asLong} visitation ordering used by {@code FastEntitySectionStorageMixin}.
 */
class VertexAndParticleMathParityTest {
    @Test
    void vertexMatrixMathMatchesJomlAcross1000RandomTransforms() {
        Random rng = new Random(0x26_02_2026L);
        Vector3f v3 = new Vector3f();
        Vector2f v2 = new Vector2f();

        for (int i = 0; i < 1000; i++) {
            Matrix4f m4 = new Matrix4f()
                .translate(rng.nextFloat() * 20f - 10f, rng.nextFloat() * 20f - 10f, rng.nextFloat() * 20f - 10f)
                .rotateZYX(rng.nextFloat() * 6.28f, rng.nextFloat() * 6.28f, rng.nextFloat() * 6.28f)
                .scale(0.1f + rng.nextFloat() * 4f, -2f + rng.nextFloat() * 4f, 0.1f + rng.nextFloat() * 4f);
            float px = rng.nextFloat() * 10f - 5f;
            float py = rng.nextFloat() * 10f - 5f;
            float pz = rng.nextFloat() * 10f - 5f;

            m4.transformPosition(px, py, pz, v3);
            assertEquals(v3.x, VertexMatrixMath.transformPosX(m4, px, py, pz), 1e-4f);
            assertEquals(v3.y, VertexMatrixMath.transformPosY(m4, px, py, pz), 1e-4f);
            assertEquals(v3.z, VertexMatrixMath.transformPosZ(m4, px, py, pz), 1e-4f);

            Matrix3x2f m2 = new Matrix3x2f()
                .translate(rng.nextFloat() * 100f - 50f, rng.nextFloat() * 100f - 50f)
                .rotate(rng.nextFloat() * 6.28f)
                .scale(0.5f + rng.nextFloat() * 3f);
            m2.transformPosition(px, py, v2);
            assertEquals(v2.x, VertexMatrixMath.transform2DX(m2, px, py), 1e-4f);
            assertEquals(v2.y, VertexMatrixMath.transform2DY(m2, px, py), 1e-4f);

            Matrix3f mn = new Matrix3f().rotationZYX(rng.nextFloat() * 6.28f, rng.nextFloat() * 6.28f, rng.nextFloat() * 6.28f)
                .scale(0.25f + rng.nextFloat() * 3f, 0.25f + rng.nextFloat() * 3f, 0.25f + rng.nextFloat() * 3f);
            float nx = rng.nextFloat() * 2f - 1f;
            float ny = rng.nextFloat() * 2f - 1f;
            float nz = rng.nextFloat() * 2f - 1f;
            if (nx * nx + ny * ny + nz * nz < 1e-4f) {
                ny = 1.0f;
            }
            mn.transform(nx, ny, nz, v3).normalize();
            float rx = VertexMatrixMath.transformNormalX(mn, nx, ny, nz);
            float ry = VertexMatrixMath.transformNormalY(mn, nx, ny, nz);
            float rz = VertexMatrixMath.transformNormalZ(mn, nx, ny, nz);
            float inv = VertexMatrixMath.invLength(rx, ry, rz);
            assertEquals(v3.x, rx * inv, 1e-5f);
            assertEquals(v3.y, ry * inv, 1e-5f);
            assertEquals(v3.z, rz * inv, 1e-5f);
        }
    }

    @Test
    void particleQuaternionBasisMatchesJomlFourCornersAcross1000RandomRotations() {
        Random rng = new Random(0x517_C0DEL);
        float[][] corners = new float[][] { { 1f, -1f }, { 1f, 1f }, { -1f, 1f }, { -1f, -1f } };

        for (int i = 0; i < 1000; i++) {
            Quaternionf q = new Quaternionf().rotationYXZ(
                rng.nextFloat() * 6.283185f,
                rng.nextFloat() * 3.141592f - 1.570796f,
                rng.nextFloat() * 6.283185f
            );
            float scale = 0.05f + rng.nextFloat() * 2.5f;
            float cx = rng.nextFloat() * 40f - 20f;
            float cy = rng.nextFloat() * 40f - 20f;
            float cz = rng.nextFloat() * 40f - 20f;

            float srx = ParticleQuaternionMath.rightX(q.x, q.y, q.z, q.w) * scale;
            float sry = ParticleQuaternionMath.rightY(q.x, q.y, q.z, q.w) * scale;
            float srz = ParticleQuaternionMath.rightZ(q.x, q.y, q.z, q.w) * scale;
            float sux = ParticleQuaternionMath.upX(q.x, q.y, q.z, q.w) * scale;
            float suy = ParticleQuaternionMath.upY(q.x, q.y, q.z, q.w) * scale;
            float suz = ParticleQuaternionMath.upZ(q.x, q.y, q.z, q.w) * scale;

            for (float[] c : corners) {
                Vector3f expected = new Vector3f(c[0], c[1], 0.0f).rotate(q).mul(scale).add(cx, cy, cz);
                float fx = cx + c[0] * srx + c[1] * sux;
                float fy = cy + c[0] * sry + c[1] * suy;
                float fz = cz + c[0] * srz + c[1] * suz;
                assertEquals(expected.x, fx, 1e-4f);
                assertEquals(expected.y, fy, 1e-4f);
                assertEquals(expected.z, fz, 1e-4f);
            }
        }
    }

    @Test
    void unsignedSectionOrderMatchesLongAvlTreeSetAcrossZeroCrossings() {
        LongAVLTreeSet avl = new LongAVLTreeSet();
        int xMin = -2, xMax = 1;
        int yMin = -2, yMax = 2;
        int zMin = -2, zMax = 1;

        for (int x = xMin; x <= xMax; x++) {
            for (int y = yMin; y <= yMax; y++) {
                for (int z = zMin; z <= zMax; z++) {
                    avl.add(SectionPos.asLong(x, y, z));
                }
            }
        }

        List<Long> vanillaOrder = new ArrayList<>();
        for (int x = xMin; x <= xMax; x++) {
            long lo = SectionPos.asLong(x, 0, 0);
            long hi = SectionPos.asLong(x, -1, -1);
            var it = avl.subSet(lo, hi + 1L).iterator();
            while (it.hasNext()) {
                vanillaOrder.add(it.nextLong());
            }
        }

        List<Long> fastOrder = new ArrayList<>();
        for (int x = xMin; x <= xMax; x++) {
            if (zMax >= 0) {
                for (int z = Math.max(0, zMin); z <= zMax; z++) {
                    appendYOrder(fastOrder, x, z, yMin, yMax);
                }
            }
            if (zMin < 0) {
                for (int z = zMin; z <= Math.min(-1, zMax); z++) {
                    appendYOrder(fastOrder, x, z, yMin, yMax);
                }
            }
        }

        assertEquals(vanillaOrder, fastOrder, "Fast direct grid lookup must visit sections in exact vanilla AVL order");
    }

    private static void appendYOrder(List<Long> out, int x, int z, int yMin, int yMax) {
        if (yMax >= 0) {
            for (int y = Math.max(0, yMin); y <= yMax; y++) {
                out.add(SectionPos.asLong(x, y, z));
            }
        }
        if (yMin < 0) {
            for (int y = yMin; y <= Math.min(-1, yMax); y++) {
                out.add(SectionPos.asLong(x, y, z));
            }
        }
    }
}
