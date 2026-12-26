package com.ludicrous.common.lighting;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Zero-allocation per-thread direct-mapped identity cache for {@link Shapes#faceShapeOccludes}.
 * Eliminates repeated {@code joinUnoptimized} + {@code joinIsNotEmpty} allocations during chunk
 * lighting around slabs, stairs, fences, and non-full blocks with 100% vanilla parity.
 */
public final class FaceOcclusionCache {
    private static final int SIZE = 256;
    private static final int MASK = SIZE - 1;
    private static final byte EMPTY = 0;
    private static final byte FALSE = 1;
    private static final byte TRUE = 2;

    private static final ThreadLocal<FaceOcclusionCache> LOCAL =
        ThreadLocal.withInitial(FaceOcclusionCache::new);

    private final VoxelShape[] keysA = new VoxelShape[SIZE];
    private final VoxelShape[] keysB = new VoxelShape[SIZE];
    private final byte[] values = new byte[SIZE];

    public static boolean faceShapeOccludesCached(VoxelShape a, VoxelShape b) {
        VoxelShape fullBlock = Shapes.block();
        if (a == fullBlock || b == fullBlock) {
            return true;
        }
        if (a.isEmpty() && b.isEmpty()) {
            return false;
        }
        return LOCAL.get().getOrCompute(a, b);
    }

    private boolean getOrCompute(VoxelShape a, VoxelShape b) {
        int hash = System.identityHashCode(a) * 31 ^ System.identityHashCode(b);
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
}
