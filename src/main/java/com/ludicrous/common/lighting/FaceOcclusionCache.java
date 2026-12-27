package com.ludicrous.common.lighting;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;

/**
 * Zero-allocation symmetric direct-mapped identity cache for {@link Shapes#faceShapeOccludes}.
 * Owned directly by each {@code LightEngine} instance (zero {@code ThreadLocal.get()} overhead and
 * automatically garbage-collected when worlds/light engines unload).
 */
public final class FaceOcclusionCache {
    private static final int SIZE = 256;
    private static final int MASK = SIZE - 1;
    private static final byte EMPTY = 0;
    private static final byte FALSE = 1;
    private static final byte TRUE = 2;

    private static final ThreadLocal<FaceOcclusionCache> TEST_LOCAL =
        ThreadLocal.withInitial(FaceOcclusionCache::new);

    private final VoxelShape[] keysA = new VoxelShape[SIZE];
    private final VoxelShape[] keysB = new VoxelShape[SIZE];
    private final byte[] values = new byte[SIZE];

    /**
     * Instance fast path used by {@code FastLightEngineMixin} (zero {@code ThreadLocal} overhead).
     */
    public boolean occludes(VoxelShape a, VoxelShape b) {
        VoxelShape fullBlock = Shapes.block();
        if (a == fullBlock || b == fullBlock) {
            return true;
        }
        if (a.isEmpty() && b.isEmpty()) {
            return false;
        }
        int hA = System.identityHashCode(a);
        int hB = System.identityHashCode(b);
        // Shapes.faceShapeOccludes is symmetric (BooleanOp.OR is commutative): canonicalize order
        // so (a, b) and (b, a) share a single cache slot, doubling effective cache capacity!
        if (hA > hB) {
            VoxelShape tmpS = a;
            a = b;
            b = tmpS;
            int tmpH = hA;
            hA = hB;
            hB = tmpH;
        }
        int hash = hA * 31 ^ hB;
        int idx = (hash ^ (hash >>> 8)) & MASK;
        byte cached = this.values[idx];
        if (cached != EMPTY && this.keysA[idx] == a && this.keysB[idx] == b) {
            return cached == TRUE;
        }
        boolean result = Shapes.faceShapeOccludes(a, b);
        this.keysA[idx] = a;
        this.keysB[idx] = b;
        this.values[idx] = result ? TRUE : FALSE;
        return result;
    }

    public void clear() {
        Arrays.fill(this.keysA, null);
        Arrays.fill(this.keysB, null);
        Arrays.fill(this.values, EMPTY);
    }

    /**
     * Static convenience helper for parity tests and benchmarks.
     */
    public static boolean faceShapeOccludesCached(VoxelShape a, VoxelShape b) {
        return TEST_LOCAL.get().occludes(a, b);
    }
}
