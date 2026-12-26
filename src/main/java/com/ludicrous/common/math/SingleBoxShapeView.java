package com.ludicrous.common.math;

/**
 * Thread-safe duck interface implemented on {@code VoxelShape} to expose safely-published
 * single-box bounds for O(1) collision and intersection fast paths.
 */
public interface SingleBoxShapeView {
    /**
     * Immutable bounds record whose {@code final} fields guarantee JMM safe publication
     * when stored in a {@code volatile} field on shared singleton {@code VoxelShape}s.
     */
    record SingleBoxBounds(
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
        /** Sentinel distinguishing classified multi-cell/empty shapes from unclassified ({@code null}). */
        public static final SingleBoxBounds COMPLEX = new SingleBoxBounds(
            Double.NaN, Double.NaN, Double.NaN,
            Double.NaN, Double.NaN, Double.NaN
        );

        public boolean isComplex() {
            return this == COMPLEX;
        }
    }

    /**
     * Returns the immutable single-box bounds if this shape is a single filled cell,
     * or {@code null} if this shape is empty or multi-cell.
     */
    SingleBoxBounds ludicrous$getSingleBoxBounds();
}
