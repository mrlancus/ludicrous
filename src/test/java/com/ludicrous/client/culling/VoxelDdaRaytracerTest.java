package com.ludicrous.client.culling;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VoxelDdaRaytracerTest {
    @Test
    void detectsSolidWallOcclusionAndLeavesOpenLineOfSightVisible() {
        // Infinite opaque wall at x == 5
        VoxelDdaRaytracer.BlockOpacitySampler wallAtX5 = (bx, by, bz) -> bx == 5;

        // Entity at x=[10..11], camera at x=0 -> completely behind wall at x=5
        assertTrue(VoxelDdaRaytracer.isBoxOccluded(
            0.5, 1.6, 0.5,
            10.0, 0.0, 0.0, 11.0, 2.0, 1.0,
            6.0, 128.0, wallAtX5
        ));

        // Open air -> visible
        assertFalse(VoxelDdaRaytracer.isBoxOccluded(
            0.5, 1.6, 0.5,
            10.0, 0.0, 0.0, 11.0, 2.0, 1.0,
            6.0, 128.0, (bx, by, bz) -> false
        ));
    }

    @Test
    void conservativeCornerCheckNeverCullsPartiallyVisibleEntity() {
        // Wall at x == 5 only covers y <= 1, leaving top of tall entity visible at y=2.5
        VoxelDdaRaytracer.BlockOpacitySampler halfWall = (bx, by, bz) -> bx == 5 && by <= 1;

        assertFalse(VoxelDdaRaytracer.isBoxOccluded(
            0.5, 1.5, 0.5,
            10.0, 0.0, 0.0, 11.0, 2.8, 1.0,
            6.0, 128.0, halfWall
        ), "Partially peeking entity must NEVER be culled");
    }

    @Test
    void respectsCloseSafetyRadiusAndMaxTraceDistance() {
        VoxelDdaRaytracer.BlockOpacitySampler solidWallAtX2 = (bx, by, bz) -> bx == 2;

        // Entity at x=4 is within 6-block safety radius -> never culled
        assertFalse(VoxelDdaRaytracer.isBoxOccluded(
            0.5, 1.5, 0.5,
            4.0, 0.0, 0.0, 5.0, 2.0, 1.0,
            6.0, 128.0, solidWallAtX2
        ));

        // Entity beyond maxTraceDistance (200 > 128) -> skipped conservatively
        assertFalse(VoxelDdaRaytracer.isBoxOccluded(
            0.5, 1.5, 0.5,
            200.0, 0.0, 0.0, 201.0, 2.0, 1.0,
            6.0, 128.0, solidWallAtX2
        ));
    }

    @Test
    void occludeTargetVoxelDifferentiatesEntitiesFromBlockEntities() {
        // Solid block ONLY at target voxel (10, 0, 0), clear air in between
        VoxelDdaRaytracer.BlockOpacitySampler targetOnly = (bx, by, bz) -> bx == 10 && by == 0 && bz == 0;

        // Block-entity mode (occludeTargetVoxel=false): target block itself is visible
        assertFalse(VoxelDdaRaytracer.isPointOccluded(0.5, 0.5, 0.5, 10.5, 0.5, 0.5, 64, targetOnly, false));
        // Entity mode (occludeTargetVoxel=true): a point inside a solid block is occluded
        assertTrue(VoxelDdaRaytracer.isPointOccluded(0.5, 0.5, 0.5, 10.5, 0.5, 0.5, 64, targetOnly, true));
    }
}
