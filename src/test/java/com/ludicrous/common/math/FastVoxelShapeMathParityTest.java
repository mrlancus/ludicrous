package com.ludicrous.common.math;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exhaustive vanilla-parity test comparing {@link FastVoxelShapeMath#collideSingleBox} directly
 * against Minecraft 26.2's vanilla {@link VoxelShape#collide} across thousands of boxes, axes,
 * movement vectors, and epsilon edge cases.
 */
class FastVoxelShapeMathParityTest {
    private static boolean isSingleCellViaReflection(VoxelShape shape) throws Exception {
        Field f = VoxelShape.class.getDeclaredField("shape");
        f.setAccessible(true);
        return FastVoxelShapeMath.isSingleFilledCell(
            (net.minecraft.world.phys.shapes.DiscreteVoxelShape) f.get(shape)
        );
    }

    @Test
    void matchesVanillaVoxelShapeCollideBitForBitForAllSingleCellShapes() throws Exception {
        VoxelShape[] singleCellShapes = new VoxelShape[] {
            Shapes.block(),
            Shapes.box(0.1, 0.0, 0.1, 0.9, 0.7, 0.9),
            Shapes.box(0.0, 0.0, 0.0, 1.0, 0.3, 1.0),
            Shapes.box(0.05, 0.05, 0.05, 0.95, 0.95, 0.95),
            Shapes.box(0.15, 0.2, 0.25, 0.85, 0.8, 0.75)
        };

        // Multi-cell CubeVoxelShapes & compound shapes must be rejected by isSingleFilledCell
        VoxelShape multiCellCube = Shapes.box(0.25, 0.125, 0.25, 0.75, 0.875, 0.75);
        VoxelShape compoundStair = Shapes.or(
            Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0),
            Shapes.box(0.0, 0.5, 0.0, 1.0, 1.0, 0.5)
        );
        assertFalse(isSingleCellViaReflection(multiCellCube), "Multi-cell CubeVoxelShape must fall back to vanilla");
        assertFalse(isSingleCellViaReflection(compoundStair), "Compound VoxelShape must fall back to vanilla");
        assertFalse(isSingleCellViaReflection(Shapes.empty()), "Empty VoxelShape must fall back to vanilla");

        Random rng = new Random(0x26_02_2026L);
        double[] edgeDistances = new double[] {
            0.0, 1.0E-8, -1.0E-8, 1.0E-7, -1.0E-7, 0.05, -0.05, 0.5, -0.5, 2.5, -2.5
        };

        for (VoxelShape shape : singleCellShapes) {
            assertTrue(isSingleCellViaReflection(shape), "Expected 1x1x1 single-cell shape: " + shape);

            double minX = shape.min(Direction.Axis.X);
            double minY = shape.min(Direction.Axis.Y);
            double minZ = shape.min(Direction.Axis.Z);
            double maxX = shape.max(Direction.Axis.X);
            double maxY = shape.max(Direction.Axis.Y);
            double maxZ = shape.max(Direction.Axis.Z);

            // 800 randomized boxes per shape x 3 axes = 12,000 exact bit-for-bit assertions
            for (int i = 0; i < 800; i++) {
                double x0 = -1.5 + rng.nextDouble() * 3.0;
                double y0 = -1.5 + rng.nextDouble() * 3.0;
                double z0 = -1.5 + rng.nextDouble() * 3.0;
                double w = 0.1 + rng.nextDouble() * 1.2;
                double h = 0.1 + rng.nextDouble() * 2.0;
                double d = 0.1 + rng.nextDouble() * 1.2;
                AABB entityBox = new AABB(x0, y0, z0, x0 + w, y0 + h, z0 + d);

                double dist = (i < edgeDistances.length)
                    ? edgeDistances[i]
                    : (-3.0 + rng.nextDouble() * 6.0);

                for (Direction.Axis axis : Direction.Axis.values()) {
                    double vanilla = shape.collide(axis, entityBox, dist);
                    double fast = FastVoxelShapeMath.collideSingleBox(
                        axis, minX, minY, minZ, maxX, maxY, maxZ, entityBox, dist
                    );
                    assertEquals(
                        vanilla, fast, 0.0,
                        () -> "Mismatch on axis=" + axis + " shape=" + shape + " box=" + entityBox + " dist=" + dist
                    );
                }
            }
        }
    }

    @Test
    void matchesVanillaAtExactEpsilonBoundariesOnAllAxes() {
        VoxelShape unit = Shapes.block();
        double eps = 1.0E-7;
        // Entity boxes positioned at exact epsilon boundary along each axis (both directions)
        AABB[] edgeBoxes = new AABB[] {
            new AABB(1.0 - eps, 0.0, 0.0, 2.0, 1.0, 1.0),
            new AABB(1.0, 0.0, 0.0, 2.0, 1.0, 1.0),
            new AABB(-1.0, 0.0, 0.0, eps, 1.0, 1.0),
            new AABB(-1.0, 0.0, 0.0, 0.0, 1.0, 1.0),
            new AABB(0.0, 1.0 - eps, 0.0, 1.0, 2.0, 1.0),
            new AABB(0.0, -1.0, 0.0, 1.0, eps, 1.0),
            new AABB(0.0, 0.0, 1.0 - eps, 1.0, 1.0, 2.0),
            new AABB(0.0, 0.0, -1.0, 1.0, 1.0, eps),
            // Exact cross-axis boundary (entityMax == shapeMin + eps)
            new AABB(0.0, 1.0, 0.0, 1.0, 2.0, eps),
            new AABB(0.0, 1.0, 1.0 - eps, 1.0, 2.0, 2.0)
        };
        double[] dists = new double[] { -1.0, -0.1, -1.0E-6, 1.0E-6, 0.1, 1.0 };

        for (AABB box : edgeBoxes) {
            for (Direction.Axis axis : Direction.Axis.values()) {
                for (double dist : dists) {
                    double vanilla = unit.collide(axis, box, dist);
                    double fast = FastVoxelShapeMath.collideSingleBox(
                        axis, 0.0, 0.0, 0.0, 1.0, 1.0, 1.0, box, dist
                    );
                    assertEquals(
                        vanilla, fast, 0.0,
                        () -> "Exact-boundary mismatch on axis=" + axis + " box=" + box + " dist=" + dist
                    );
                }
            }
        }
    }
}
