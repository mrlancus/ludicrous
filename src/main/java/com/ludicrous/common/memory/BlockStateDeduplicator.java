package com.ludicrous.common.memory;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe canonicalizer for immutable {@code BlockStateBase.Cache} instances and
 * per-face {@code VoxelShape[]} occlusion arrays shared across Client, Singleplayer, and Dedicated Server.
 * Preserves 100% vanilla parity while eliminating thousands of duplicate heap allocations.
 */
public final class BlockStateDeduplicator {
    private static final ConcurrentHashMap<CacheKey, Object> CANONICAL_CACHES = new ConcurrentHashMap<>(256);
    private static final ConcurrentHashMap<ShapeArrayKey, VoxelShape[]> CANONICAL_OCCLUSION_ARRAYS = new ConcurrentHashMap<>(256);

    private BlockStateDeduplicator() {
    }

    /**
     * Interns an immutable {@code BlockBehaviour.BlockStateBase.Cache} instance by value equality.
     */
    @SuppressWarnings("unchecked")
    public static <T> T deduplicateCache(T cache) {
        if (!(cache instanceof BlockStateCacheView view)) {
            return cache;
        }
        CacheKey key = new CacheKey(
            view.ludicrous$collisionShape(),
            view.ludicrous$largeCollisionShape(),
            view.ludicrous$isCollisionShapeFullBlock(),
            view.ludicrous$faceSturdy()
        );
        Object existing = CANONICAL_CACHES.putIfAbsent(key, cache);
        if (existing != null) {
            LudicrousBootstrap.metrics().recordDeduplicatedBlockStateObject();
            return (T) existing;
        }
        return cache;
    }

    /**
     * Interns a 6-face {@code VoxelShape[]} occlusion array by element equality.
     */
    public static VoxelShape[] deduplicateOcclusionArray(VoxelShape[] shapes) {
        if (shapes == null || shapes.length == 0) {
            return shapes;
        }
        ShapeArrayKey key = new ShapeArrayKey(shapes);
        VoxelShape[] existing = CANONICAL_OCCLUSION_ARRAYS.putIfAbsent(key, shapes);
        if (existing != null) {
            if (existing != shapes) {
                LudicrousBootstrap.metrics().recordDeduplicatedBlockStateObject();
            }
            return existing;
        }
        return shapes;
    }

    public static int uniqueCacheCount() {
        return CANONICAL_CACHES.size();
    }

    public static int uniqueOcclusionArrayCount() {
        return CANONICAL_OCCLUSION_ARRAYS.size();
    }

    public static void clearForTests() {
        CANONICAL_CACHES.clear();
        CANONICAL_OCCLUSION_ARRAYS.clear();
    }

    private static final class CacheKey {
        private final VoxelShape collisionShape;
        private final boolean largeCollisionShape;
        private final boolean isFullBlock;
        private final boolean[] faceSturdy;
        private final int hash;

        CacheKey(VoxelShape collisionShape, boolean largeCollisionShape, boolean isFullBlock, boolean[] faceSturdy) {
            this.collisionShape = collisionShape;
            this.largeCollisionShape = largeCollisionShape;
            this.isFullBlock = isFullBlock;
            this.faceSturdy = faceSturdy;
            int h = Objects.hashCode(collisionShape);
            h = 31 * h + Boolean.hashCode(largeCollisionShape);
            h = 31 * h + Boolean.hashCode(isFullBlock);
            h = 31 * h + Arrays.hashCode(faceSturdy);
            this.hash = h;
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof CacheKey other)) return false;
            return this.largeCollisionShape == other.largeCollisionShape
                && this.isFullBlock == other.isFullBlock
                && Objects.equals(this.collisionShape, other.collisionShape)
                && Arrays.equals(this.faceSturdy, other.faceSturdy);
        }
    }

    private static final class ShapeArrayKey {
        private final VoxelShape[] shapes;
        private final int hash;

        ShapeArrayKey(VoxelShape[] shapes) {
            this.shapes = shapes;
            this.hash = Arrays.hashCode(shapes);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof ShapeArrayKey other)) return false;
            return Arrays.equals(this.shapes, other.shapes);
        }
    }
}
