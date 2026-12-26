package com.ludicrous.common.math;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;

/**
 * Pure, 100% vanilla-parity fast collision solver for single-AABB {@code VoxelShape}s
 * (full cubes, slabs, carpets, chests, etc.) which account for the vast majority of terrain collisions.
 */
public final class FastVoxelShapeMath {
    private static final double EPSILON = Shapes.EPSILON; // 1.0E-7

    private FastVoxelShapeMath() {
    }

    /**
     * Returns {@code true} iff {@code shape} represents exactly one filled 1x1x1 cell
     * (meaning the entire VoxelShape is a single contiguous axis-aligned box).
     */
    public static boolean isSingleFilledCell(DiscreteVoxelShape shape) {
        return shape != null
            && shape.getXSize() == 1
            && shape.getYSize() == 1
            && shape.getZSize() == 1
            && shape.isFull(0, 0, 0);
    }

    /**
     * Computes exact vanilla-equivalent {@code VoxelShape#collide(Axis, AABB, double)} for a
     * single non-empty axis-aligned box {@code [minX..maxX, minY..maxY, minZ..maxZ]}.
     */
    public static double collideSingleBox(
        Direction.Axis axis,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ,
        AABB entityBox,
        double maxDist
    ) {
        if (Math.abs(maxDist) < EPSILON) {
            return 0.0;
        }

        return switch (axis) {
            case X -> {
                if (entityBox.maxY - EPSILON <= minY || entityBox.minY + EPSILON >= maxY
                    || entityBox.maxZ - EPSILON <= minZ || entityBox.minZ + EPSILON >= maxZ) {
                    yield maxDist;
                }
                yield clampAxisMovement(minX, maxX, entityBox.minX, entityBox.maxX, maxDist);
            }
            case Y -> {
                if (entityBox.maxX - EPSILON <= minX || entityBox.minX + EPSILON >= maxX
                    || entityBox.maxZ - EPSILON <= minZ || entityBox.minZ + EPSILON >= maxZ) {
                    yield maxDist;
                }
                yield clampAxisMovement(minY, maxY, entityBox.minY, entityBox.maxY, maxDist);
            }
            case Z -> {
                if (entityBox.maxX - EPSILON <= minX || entityBox.minX + EPSILON >= maxX
                    || entityBox.maxY - EPSILON <= minY || entityBox.minY + EPSILON >= maxY) {
                    yield maxDist;
                }
                yield clampAxisMovement(minZ, maxZ, entityBox.minZ, entityBox.maxZ, maxDist);
            }
        };
    }

    private static double clampAxisMovement(
        double shapeMin,
        double shapeMax,
        double entityMin,
        double entityMax,
        double maxDist
    ) {
        if (maxDist > 0.0 && entityMax <= shapeMin + EPSILON) {
            double gap = shapeMin - entityMax;
            if (gap >= -EPSILON) {
                return Math.min(maxDist, gap);
            }
        } else if (maxDist < 0.0 && entityMin >= shapeMax - EPSILON) {
            double gap = shapeMax - entityMin;
            if (gap <= EPSILON) {
                return Math.max(maxDist, gap);
            }
        }
        return maxDist;
    }
}
