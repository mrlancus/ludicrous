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
        if (facing == null) {
            return false;
        }
        double dot = (camX - entityX) * facing.getStepX()
            + (camY - entityY) * facing.getStepY()
            + (camZ - entityZ) * facing.getStepZ();
        return dot < -WALL_MOUNT_BACKFACE_MARGIN;
    }

    /**
     * Evaluates whether an interior face between two adjacent leaf blocks should be skipped based
     * on the configured {@link LeafCullingMode}.
     */
    public static boolean shouldSkipAdjacentLeafFace(
        LeafCullingMode mode,
        Direction face,
        int stateDistance,
        int adjacentDistance
    ) {
        if (mode == null || mode == LeafCullingMode.OFF) {
            return false;
        }
        return switch (mode) {
            case OFF -> false;
            case DEPTH_1 -> true;
            case CHECKERED -> {
                // Deterministic axis + distance parity skips ~50% of interior faces seamlessly across chunk borders
                int axisParity = face.getAxis().ordinal() + stateDistance;
                yield (axisParity & 1) == 0;
            }
            case DEPTH_2 -> stateDistance <= 5 && adjacentDistance <= 5;
            case HOLLOW -> stateDistance <= 3 && adjacentDistance <= 3;
        };
    }
}
