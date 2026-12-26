package com.ludicrous.client.culling;

import com.ludicrous.config.LeafCullingMode;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FaceCullingMathTest {
    @Test
    void cullsSignFrontAndBackTextCorrectlyAcrossOrientations() {
        // Sign facing SOUTH (yRot = 0 -> front normal = (0, +1))
        assertFalse(FaceCullingMath.shouldCullSignFront(0.5, 0.5, 0.0f, 0.5, 5.0));
        assertTrue(FaceCullingMath.shouldCullSignBack(0.5, 0.5, 0.0f, 0.5, 5.0));

        // Camera behind SOUTH sign (at z = -5)
        assertTrue(FaceCullingMath.shouldCullSignFront(0.5, 0.5, 0.0f, 0.5, -5.0));
        assertFalse(FaceCullingMath.shouldCullSignBack(0.5, 0.5, 0.0f, 0.5, -5.0));

        // Sign facing EAST (yRot = -90 -> front normal = (+1, 0))
        assertFalse(FaceCullingMath.shouldCullSignFront(0.5, 0.5, -90.0f, 5.0, 0.5));
        assertTrue(FaceCullingMath.shouldCullSignBack(0.5, 0.5, -90.0f, 5.0, 0.5));
        assertTrue(FaceCullingMath.shouldCullSignFront(0.5, 0.5, -90.0f, -5.0, 0.5));
    }

    @Test
    void cullsWallMountedItemFramesAndPaintingsOnlyFromBehind() {
        // Item frame mounted facing NORTH (-Z)
        assertFalse(FaceCullingMath.isViewedFromBehind(0.5, 1.5, 0.5, Direction.NORTH, 0.5, 1.5, -3.0));
        assertTrue(FaceCullingMath.isViewedFromBehind(0.5, 1.5, 0.5, Direction.NORTH, 0.5, 1.5, 3.0));
        // Close glancing angle stays visible
        assertFalse(FaceCullingMath.isViewedFromBehind(0.5, 1.5, 0.5, Direction.NORTH, 0.5, 1.5, 0.55));
    }

    @Test
    void leafCullingModesFollowExpectedAggressivenessAndWorkOnPersistentLeaves() {
        // OFF never skips
        assertFalse(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.OFF, Direction.UP, 1, 1));
        // DEPTH_1 skips all shared faces even on persistent leaves (distance = 7)
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.DEPTH_1, Direction.UP, 7, 7));
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.DEPTH_1, Direction.NORTH, 7, 7));
        // CHECKERED skips strictly POSITIVE faces (exact 50% shared-face cut with zero holes)
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.CHECKERED, Direction.EAST, 7, 7));
        assertFalse(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.CHECKERED, Direction.WEST, 7, 7));
        // DEPTH_2 skips horizontal shared faces + UP, keeps DOWN
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.DEPTH_2, Direction.NORTH, 7, 7));
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.DEPTH_2, Direction.UP, 7, 7));
        assertFalse(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.DEPTH_2, Direction.DOWN, 7, 7));
        // HOLLOW skips only vertical interior faces (UP/DOWN), preserving horizontal silhouettes
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.HOLLOW, Direction.UP, 7, 7));
        assertTrue(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.HOLLOW, Direction.DOWN, 7, 7));
        assertFalse(FaceCullingMath.shouldSkipAdjacentLeafFace(LeafCullingMode.HOLLOW, Direction.EAST, 7, 7));
    }
}
