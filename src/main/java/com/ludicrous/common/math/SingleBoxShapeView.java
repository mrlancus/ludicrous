package com.ludicrous.common.math;

/**
 * Duck-interface implemented by {@code VoxelShapeFastCollideMixin} allowing zero-allocation
 * single-box classification checks from {@code FastVoxelShapeJoinMixin} without allocating
 * per-shape wrapper objects on short-lived {@code VoxelShape#move} instances.
 */
public interface SingleBoxShapeView {
    boolean ludicrous$isSingleBox();

    /**
     * Kept for backward compatibility with unit tests and benchmarks.
     */
    record SingleBoxBounds(
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
    }
}
