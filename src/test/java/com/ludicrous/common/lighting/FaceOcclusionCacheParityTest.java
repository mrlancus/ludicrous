package com.ludicrous.common.lighting;

import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies exact parity of {@link FaceOcclusionCache} against vanilla {@link Shapes#faceShapeOccludes}
 * across full blocks, empty shapes, slabs, stairs, fences, and partial boxes.
 */
class FaceOcclusionCacheParityTest {
    @Test
    void matchesVanillaFaceShapeOccludesAcrossComplexShapesAndRepeatedHits() {
        VoxelShape bottomSlab = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);
        VoxelShape topSlab = Shapes.box(0.0, 0.5, 0.0, 1.0, 1.0, 1.0);
        VoxelShape leftHalf = Shapes.box(0.0, 0.0, 0.0, 0.5, 1.0, 1.0);
        VoxelShape rightHalf = Shapes.box(0.5, 0.0, 0.0, 1.0, 1.0, 1.0);
        VoxelShape fencePost = Shapes.box(0.375, 0.0, 0.375, 0.625, 1.0, 0.625);
        VoxelShape stair = Shapes.or(bottomSlab, Shapes.box(0.0, 0.5, 0.0, 1.0, 1.0, 0.5));

        VoxelShape[] shapes = {
            Shapes.empty(), Shapes.block(), bottomSlab, topSlab, leftHalf, rightHalf, fencePost, stair
        };

        // Run 3 passes so both cold misses and warm cache hits are validated
        for (int pass = 0; pass < 3; pass++) {
            for (VoxelShape a : shapes) {
                for (VoxelShape b : shapes) {
                    boolean expected = Shapes.faceShapeOccludes(a, b);
                    boolean actual = FaceOcclusionCache.faceShapeOccludesCached(a, b);
                    assertEquals(expected, actual, "faceShapeOccludes mismatch on pass " + pass);
                }
            }
        }
    }
}
