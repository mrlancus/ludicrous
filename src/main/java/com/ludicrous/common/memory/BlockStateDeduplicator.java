package com.ludicrous.common.memory;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import it.unimi.dsi.fastutil.doubles.DoubleArrayList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe canonicalizer for immutable {@code BlockStateBase.Cache} instances,
 * standard {@link VoxelShape} geometries, and per-face {@code VoxelShape[]} occlusion arrays
 * shared across Client, Singleplayer, and Dedicated Server.
 *
 * <p>Always preserves singleton {@link Shapes#block()} and {@link Shapes#empty()} reference identity
 * (never mutating vanilla's shared static occlusion arrays in-place) and skips {@code Cache}
 * deduplication if another mod adds custom fields to {@code BlockBehaviour.BlockStateBase.Cache}.</p>
 */
public final class BlockStateDeduplicator {
    private static final ConcurrentHashMap<CacheKey, Object> CANONICAL_CACHES = new ConcurrentHashMap<>(256);
    private static final ConcurrentHashMap<ShapeArrayKey, VoxelShape[]> CANONICAL_OCCLUSION_ARRAYS = new ConcurrentHashMap<>(256);
    private static final ConcurrentHashMap<StructuralShapeKey, VoxelShape> CANONICAL_SHAPES = new ConcurrentHashMap<>(512);

    private static volatile boolean cacheFieldCheckDone;
    private static volatile boolean cacheSafeToDeduplicate = true;

    private BlockStateDeduplicator() {
    }

    private static boolean isCacheSafeToDeduplicate(Class<?> cacheClass) {
        if (cacheFieldCheckDone) {
            return cacheSafeToDeduplicate;
        }
        // Vanilla BlockBehaviour.BlockStateBase.Cache has exactly 4 instance fields
        // (collisionShape, largeCollisionShape, isCollisionShapeFullBlock, faceSturdy) plus static DIRECTIONS/SUPPORT_TYPE_COUNT.
        // If another mod injects extra instance fields onto Cache, skip Cache aliasing to avoid corrupting mod state!
        int instanceFields = 0;
        for (var field : cacheClass.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) {
                instanceFields++;
            }
        }
        boolean safe = instanceFields == 4;
        cacheSafeToDeduplicate = safe;
        cacheFieldCheckDone = true;
        return safe;
    }

    /**
     * Canonicalizes standard immutable vanilla {@link VoxelShape} instances ({@link ArrayVoxelShape}
     * and {@link CubeVoxelShape}) by structural geometry and coordinate grid equality.
     * Preserves {@link Shapes#block()} and {@link Shapes#empty()} singleton identity strictly.
     */
    public static VoxelShape canonicalizeShape(VoxelShape shape) {
        if (shape == null) {
            return null;
        }
        VoxelShape fullBlock = Shapes.block();
        if (shape == fullBlock) {
            return fullBlock;
        }
        VoxelShape empty = Shapes.empty();
        if (shape == empty) {
            return empty;
        }
        Class<?> cls = shape.getClass();
        if (cls != ArrayVoxelShape.class && cls != CubeVoxelShape.class) {
            return shape;
        }
        // Ensure Shapes.block() / Shapes.empty() ALWAYS win canonical identity for [0,1]^3 and empty shapes
        if (shape.isEmpty()) {
            return empty;
        }
        StructuralShapeKey key = StructuralShapeKey.from(shape);
        if (key.isUnitCube()) {
            return fullBlock;
        }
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
     * while preserving {@code collisionShape == Shapes.block()} identity and mod field safety.
     */
    @SuppressWarnings("unchecked")
    public static <T> T deduplicateCache(T cache) {
        if (!(cache instanceof BlockStateCacheView view)) {
            return cache;
        }
        if (!isCacheSafeToDeduplicate(cache.getClass())) {
            return cache;
        }
        VoxelShape rawCollision = view.ludicrous$collisionShape();
        VoxelShape canonicalCollision = canonicalizeShape(rawCollision);
        // Never alias a Cache whose collisionShape IS Shapes.block() with one whose collisionShape != Shapes.block()
        boolean isExactFullBlockRef = (rawCollision == Shapes.block());
        CacheKey key = new CacheKey(
            canonicalCollision,
            isExactFullBlockRef,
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
     * Interns a 6-face {@code VoxelShape[]} occlusion array WITHOUT mutating the caller's array
     * in-place (preserving vanilla's shared static {@code FULL_BLOCK_OCCLUSION_SHAPES} / {@code EMPTY_OCCLUSION_SHAPES}).
     */
    public static VoxelShape[] deduplicateOcclusionArray(VoxelShape[] shapes) {
        if (shapes == null || shapes.length == 0) {
            return shapes;
        }
        // Fast check: vanilla's all-block or all-empty arrays are already shared singletons
        VoxelShape fullBlock = Shapes.block();
        VoxelShape empty = Shapes.empty();
        boolean allSingletons = true;
        for (VoxelShape s : shapes) {
            if (s != fullBlock && s != empty) {
                allSingletons = false;
                break;
            }
        }
        VoxelShape[] working = shapes;
        if (!allSingletons) {
            VoxelShape[] copy = null;
            for (int i = 0; i < shapes.length; i++) {
                VoxelShape orig = shapes[i];
                VoxelShape canon = canonicalizeShape(orig);
                if (canon != orig) {
                    if (copy == null) {
                        copy = shapes.clone();
                    }
                    copy[i] = canon;
                }
            }
            if (copy != null) {
                working = copy;
            }
        }
        ShapeArrayKey key = new ShapeArrayKey(working);
        VoxelShape[] existing = CANONICAL_OCCLUSION_ARRAYS.putIfAbsent(key, working);
        if (existing != null) {
            if (existing != shapes) {
                LudicrousBootstrap.metrics().recordDeduplicatedBlockStateObject();
            }
            return existing;
        }
        return working;
    }

    /**
     * Releases temporary bootstrap interning maps once block state registration has completed
     * so lookup keys do not remain pinned in heap for the rest of the session.
     */
    public static void clearBootstrapInternMaps() {
        CANONICAL_CACHES.clear();
        CANONICAL_OCCLUSION_ARRAYS.clear();
        CANONICAL_SHAPES.clear();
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
        cacheFieldCheckDone = false;
        cacheSafeToDeduplicate = true;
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

        boolean isUnitCube() {
            return boxes.length == 6
                && boxes[0] == 0.0 && boxes[1] == 0.0 && boxes[2] == 0.0
                && boxes[3] == 1.0 && boxes[4] == 1.0 && boxes[5] == 1.0;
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
        private final boolean isExactFullBlockRef;
        private final boolean largeCollisionShape;
        private final boolean isFullBlock;
        private final boolean[] faceSturdy;
        private final int hash;

        CacheKey(
            VoxelShape collisionShape,
            boolean isExactFullBlockRef,
            boolean largeCollisionShape,
            boolean isFullBlock,
            boolean[] faceSturdy
        ) {
            this.collisionShape = collisionShape;
            this.isExactFullBlockRef = isExactFullBlockRef;
            this.largeCollisionShape = largeCollisionShape;
            this.isFullBlock = isFullBlock;
            this.faceSturdy = faceSturdy;
            int h = Objects.hashCode(collisionShape);
            h = 31 * h + Boolean.hashCode(isExactFullBlockRef);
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
            return this.isExactFullBlockRef == other.isExactFullBlockRef
                && this.largeCollisionShape == other.largeCollisionShape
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
