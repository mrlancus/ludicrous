package com.ludicrous.client.culling;

import com.ludicrous.config.LeafCullingMode;
import net.minecraft.core.Direction;

/**
 * Pure geometric back-face and interior leaf-face culling math (zero OpenGL / zero world mutation).
 * Cuts Intel integrated GPU fragment overdraw and font submissions while preserving visual parity.
 */
public final class FaceCullingMath {
    private static final double SIGN_BACKFACE_MARGIN = 0.15;
    private static final double WALL_MOUNT_BACKFACE_MARGIN = 0.15;

    private FaceCullingMath() {
    }

    /**
     * Returns {@code true} if the front text face of a sign at {@code (signCenterX, signCenterZ)}
     * with yaw {@code yRotationDegrees} is strictly facing away from the camera and can be skipped.
     */
    public static boolean shouldCullSignFront(
        double signCenterX, double signCenterZ,
        float yRotationDegrees,
        double camX, double camZ
    ) {
        return signFrontDot(signCenterX, signCenterZ, yRotationDegrees, camX, camZ) < -SIGN_BACKFACE_MARGIN;
    }

    /**
     * Returns {@code true} if the back text face of a sign is strictly facing away from the camera.
     */
    public static boolean shouldCullSignBack(
        double signCenterX, double signCenterZ,
        float yRotationDegrees,
        double camX, double camZ
    ) {
        return signFrontDot(signCenterX, signCenterZ, yRotationDegrees, camX, camZ) > SIGN_BACKFACE_MARGIN;
    }

    private static double signFrontDot(
        double signCenterX, double signCenterZ,
        float yRotationDegrees,
        double camX, double camZ
    ) {
        double rad = Math.toRadians(yRotationDegrees);
        double normalX = -Math.sin(rad);
        double normalZ = Math.cos(rad);
        return (camX - signCenterX) * normalX + (camZ - signCenterZ) * normalZ;
    }

    /**
     * Returns {@code true} if a flat wall-mounted entity (Item Frame or Painting) facing
     * {@code facing} is strictly viewed from behind its mounting plane.
     */
    public static boolean isViewedFromBehind(
        double entityX, double entityY, double entityZ,
        Direction facing,
        double camX, double camY, double camZ
    ) {
        return isViewedFromBehind(entityX, entityY, entityZ, facing, camX, camY, camZ, WALL_MOUNT_BACKFACE_MARGIN);
    }

    /**
     * Returns {@code true} if a wall-mounted entity facing {@code facing} is strictly behind
     * its mounting plane by at least {@code margin} blocks.
     */
    public static boolean isViewedFromBehind(
        double entityX, double entityY, double entityZ,
        Direction facing,
        double camX, double camY, double camZ,
        double margin
    ) {
        if (facing == null) {
            return false;
        }
        double dot = (camX - entityX) * facing.getStepX()
            + (camY - entityY) * facing.getStepY()
            + (camZ - entityZ) * facing.getStepZ();
        return dot < -margin;
    }

    /**
     * Evaluates whether an interior face between two adjacent leaf blocks should be skipped based
     * on the configured {@link LeafCullingMode}.
     *
     * <p>Modes work cleanly for both natural tree canopies AND player-placed persistent leaves (Audit H6):
     * <ul>
     *   <li>{@link LeafCullingMode#DEPTH_1}: Skips all shared faces between adjacent leaves (max FPS).</li>
     *   <li>{@link LeafCullingMode#CHECKERED}: Skips exactly one of each pair of coplanar shared faces
     *       ({@code POSITIVE} axis direction), cutting interior leaf overdraw by exactly 50% with zero holes.</li>
     *   <li>{@link LeafCullingMode#DEPTH_2}: Skips all horizontal shared faces + positive vertical faces (~67% cut).</li>
     *   <li>{@link LeafCullingMode#HOLLOW}: Conservative ~33% cut skipping shared vertical interior faces only
     *       so horizontal tree silhouettes stay lush and full.</li>
     * </ul>
     */
    public static boolean shouldSkipAdjacentLeafFace(
        LeafCullingMode mode,
        Direction face,
        int stateDistance,
        int adjacentDistance
    ) {
        if (mode == null || mode == LeafCullingMode.OFF || face == null) {
            return false;
        }
        return switch (mode) {
            case OFF -> false;
            case DEPTH_1 -> true;
            case CHECKERED -> face.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            case DEPTH_2 -> face.getAxis() != Direction.Axis.Y || face == Direction.UP;
            case HOLLOW -> face == Direction.UP || face == Direction.DOWN;
        };
    }
}
