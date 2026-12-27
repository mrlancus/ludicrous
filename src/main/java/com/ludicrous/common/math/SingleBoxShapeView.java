package com.ludicrous.common.math;

import net.minecraft.core.Direction;

/**
 * Duck-interface implemented by {@code VoxelShapeFastCollideMixin} allowing zero-allocation
 * single-box classification and coordinate access from {@code FastVoxelShapeJoinMixin} without
 * allocating {@code CubePointRange} or wrapper objects on {@code Shapes.block()} / moved shapes.
 */
public interface SingleBoxShapeView {
    boolean ludicrous$isSingleBox();

    double ludicrous$singleMin(Direction.Axis axis);

    double ludicrous$singleMax(Direction.Axis axis);

    /**
     * Kept for backward compatibility with unit tests and benchmarks.
     */
    record SingleBoxBounds(
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
    }
}
