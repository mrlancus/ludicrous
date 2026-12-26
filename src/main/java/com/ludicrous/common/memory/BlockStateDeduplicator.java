package com.ludicrous.common.memory;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe canonicalizer for immutable {@code BlockStateBase.Cache} instances,
 * standard {@link VoxelShape} geometries, and per-face {@code VoxelShape[]} occlusion arrays
 * shared across Client, Singleplayer, and Dedicated Server.
 * Preserves 100% vanilla parity while eliminating thousands of duplicate heap allocations.
 */
public final class BlockStateDeduplicator {
    private static final ConcurrentHashMap<CacheKey, Object> CANONICAL_CACHES = new ConcurrentHashMap<>(256);
    private static final ConcurrentHashMap<ShapeArrayKey, VoxelShape[]> CANONICAL_OCCLUSION_ARRAYS = new ConcurrentHashMap<>(256);
    private static final ConcurrentHashMap<StructuralShapeKey, VoxelShape> CANONICAL_SHAPES = new ConcurrentHashMap<>(512);

    private BlockStateDeduplicator() {
    }

    /**
     * Canonicalizes standard immutable vanilla {@link VoxelShape} instances ({@link ArrayVoxelShape}
     * and {@link CubeVoxelShape}) by structural geometry and coordinate grid equality.
     * Leaves custom modded subclasses untouched.
     */
    public static VoxelShape canonicalizeShape(VoxelShape shape) {
        if (shape == null) {
            return null;
        }
        Class<?> cls = shape.getClass();
        if (cls != ArrayVoxelShape.class && cls != CubeVoxelShape.class) {
            return shape;
        }
        StructuralShapeKey key = StructuralShapeKey.from(shape);
        VoxelShape existing = CANONICAL_SHAPES.putIfAbsent(key, shape);
        if (existing != null) {
            if (existing != shape) {
                LudicrousBootstrap.metrics().recordDeduplicatedBlockStateObject();
            }
            return existing;
        }
        return shape;
    }

    /**
     * Interns an immutable {@code BlockBehaviour.BlockStateBase.Cache} instance by value equality
     * (using structural {@link VoxelShape} identity so identical slab/stair/fence shapes deduplicate).
     */
    @SuppressWarnings("unchecked")
    public static <T> T deduplicateCache(T cache) {
        if (!(cache instanceof BlockStateCacheView view)) {
            return cache;
        }
        VoxelShape canonicalCollision = canonicalizeShape(view.ludicrous$collisionShape());
        CacheKey key = new CacheKey(
            canonicalCollision,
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
     * Interns a 6-face {@code VoxelShape[]} occlusion array after canonicalizing its element shapes.
     */
    public static VoxelShape[] deduplicateOcclusionArray(VoxelShape[] shapes) {
        if (shapes == null || shapes.length == 0) {
            return shapes;
        }
        for (int i = 0; i < shapes.length; i++) {
            shapes[i] = canonicalizeShape(shapes[i]);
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

    public static int uniqueShapeCount() {
        return CANONICAL_SHAPES.size();
    }

    public static void clearForTests() {
        CANONICAL_CACHES.clear();
        CANONICAL_OCCLUSION_ARRAYS.clear();
        CANONICAL_SHAPES.clear();
    }

    private static final class StructuralShapeKey {
        private final Class<?> shapeClass;
        private final double[] xs;
        private final double[] ys;
        private final double[] zs;
        private final double[] boxes;
        private final int hash;

        private StructuralShapeKey(Class<?> shapeClass, double[] xs, double[] ys, double[] zs, double[] boxes) {
            this.shapeClass = shapeClass;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            this.boxes = boxes;
            int h = shapeClass.hashCode();
            h = 31 * h + Arrays.hashCode(xs);
            h = 31 * h + Arrays.hashCode(ys);
            h = 31 * h + Arrays.hashCode(zs);
            h = 31 * h + Arrays.hashCode(boxes);
            this.hash = h;
        }

        static StructuralShapeKey from(VoxelShape shape) {
            double[] xs = shape.getCoords(Direction.Axis.X).toDoubleArray();
            double[] ys = shape.getCoords(Direction.Axis.Y).toDoubleArray();
            double[] zs = shape.getCoords(Direction.Axis.Z).toDoubleArray();
            DoubleArrayList boxCoords = new DoubleArrayList(6);
            shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
                boxCoords.add(minX);
                boxCoords.add(minY);
                boxCoords.add(minZ);
                boxCoords.add(maxX);
                boxCoords.add(maxY);
                boxCoords.add(maxZ);
            });
            return new StructuralShapeKey(shape.getClass(), xs, ys, zs, boxCoords.toDoubleArray());
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) return true;
            if (!(obj instanceof StructuralShapeKey other)) return false;
            return this.shapeClass == other.shapeClass
                && Arrays.equals(this.xs, other.xs)
                && Arrays.equals(this.ys, other.ys)
                && Arrays.equals(this.zs, other.zs)
                && Arrays.equals(this.boxes, other.boxes);
        }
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
