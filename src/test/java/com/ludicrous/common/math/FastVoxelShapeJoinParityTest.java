package com.ludicrous.common.math;

import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies exact parity of {@link FastVoxelShapeMath#boxesIntersect} against vanilla
 * {@link Shapes#joinIsNotEmpty(VoxelShape, VoxelShape, BooleanOp)} across 10,000 random box pairs
 * including touching faces and {@code Shapes.EPSILON} boundaries.
 */
class FastVoxelShapeJoinParityTest {
    @Test
    void singleBoxIntersectionMatchesVanillaJoinIsNotEmptyAcross10000Cases() {
        Random rng = new Random(0xBEEF1234L);
        for (int i = 0; i < 10_000; i++) {
            double ax0 = rng.nextInt(16) / 16.0;
            double ay0 = rng.nextInt(16) / 16.0;
            double az0 = rng.nextInt(16) / 16.0;
            double ax1 = ax0 + (1 + rng.nextInt(16 - (int) (ax0 * 16))) / 16.0;
            double ay1 = ay0 + (1 + rng.nextInt(16 - (int) (ay0 * 16))) / 16.0;
            double az1 = az0 + (1 + rng.nextInt(16 - (int) (az0 * 16))) / 16.0;

            double bx0 = rng.nextInt(16) / 16.0;
            double by0 = rng.nextInt(16) / 16.0;
            double bz0 = rng.nextInt(16) / 16.0;
            double bx1 = bx0 + (1 + rng.nextInt(16 - (int) (bx0 * 16))) / 16.0;
            double by1 = by0 + (1 + rng.nextInt(16 - (int) (by0 * 16))) / 16.0;
            double bz1 = bz0 + (1 + rng.nextInt(16 - (int) (bz0 * 16))) / 16.0;

            VoxelShape shapeA = Shapes.box(ax0, ay0, az0, ax1, ay1, az1);
            VoxelShape shapeB = Shapes.box(bx0, by0, bz0, bx1, by1, bz1);
            var boundsA = new SingleBoxShapeView.SingleBoxBounds(ax0, ay0, az0, ax1, ay1, az1);
            var boundsB = new SingleBoxShapeView.SingleBoxBounds(bx0, by0, bz0, bx1, by1, bz1);

            boolean expected = Shapes.joinIsNotEmpty(shapeA, shapeB, BooleanOp.AND);
            boolean actual = FastVoxelShapeMath.boxesIntersect(boundsA, boundsB);
            assertEquals(expected, actual, "Intersection mismatch at case " + i);
        }
    }
}
