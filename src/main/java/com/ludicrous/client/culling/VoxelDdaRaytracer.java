package com.ludicrous.client.culling;

/**
 * Allocation-free 3D Amanatides & Woo DDA voxel raytracer used off-thread for conservative
 * entity, block-entity, and particle occlusion culling.
 *
 * <p>Conservative contract: an AABB is considered occluded ONLY if rays to its center AND all 8
 * corners hit an opaque occluding block before reaching the target box. If any single ray has a
 * clear line of sight (or reaches an unloaded chunk), the target is treated as visible.
 */
public final class VoxelDdaRaytracer {
    @FunctionalInterface
    public interface BlockOpacitySampler {
        /**
         * Returns {@code true} iff the voxel at {@code (bx, by, bz)} is a full opaque occluder.
         * Unloaded chunks or non-opaque blocks MUST return {@code false}.
         */
        boolean isOpaqueFullBlock(int bx, int by, int bz);
    }

    private VoxelDdaRaytracer() {
    }

    /**
     * Exact squared distance from point {@code (px, py, pz)} to the closest point on an AABB
     * (0 if the point is inside the box). Ensures large mobs (Ghasts, Ravagers, Giants) are
     * never falsely culled when their feet are outside {@code closeSafetyRadius} (Audit M2).
     */
    public static double distanceSqToBox(
        double px, double py, double pz,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
        double dx = px < minX ? minX - px : (px > maxX ? px - maxX : 0.0);
        double dy = py < minY ? minY - py : (py > maxY ? py - maxY : 0.0);
        double dz = pz < minZ ? minZ - pz : (pz > maxZ ? pz - maxZ : 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * Tests whether a single target point is strictly occluded behind at least one opaque full block
     * before reaching the target voxel.
     */
    public static boolean isPointOccluded(
        double camX, double camY, double camZ,
        double targetX, double targetY, double targetZ,
        int maxSteps,
        BlockOpacitySampler sampler
    ) {
        return isPointOccluded(camX, camY, camZ, targetX, targetY, targetZ, maxSteps, sampler, false);
    }

    /**
     * Tests whether a single target point is occluded by an opaque full block.
     *
     * @param occludeTargetVoxel when {@code true} (used for entities), an opaque full block at the
     *                           target voxel itself also counts as occluding (preventing standing
     *                           mobs whose bottom corners touch a solid floor from reading visible).
     *                           When {@code false} (used for block entities), reaching the target
     *                           voxel stops before checking opacity so solid block entities remain visible.
     */
    public static boolean isPointOccluded(
        double camX, double camY, double camZ,
        double targetX, double targetY, double targetZ,
        int maxSteps,
        BlockOpacitySampler sampler,
        boolean occludeTargetVoxel
    ) {
        int startX = floorInt(camX);
        int startY = floorInt(camY);
        int startZ = floorInt(camZ);

        int endX = floorInt(targetX);
        int endY = floorInt(targetY);
        int endZ = floorInt(targetZ);

        if (startX == endX && startY == endY && startZ == endZ) {
            return false;
        }

        double dx = targetX - camX;
        double dy = targetY - camY;
        double dz = targetZ - camZ;

        int stepX = dx > 0 ? 1 : (dx < 0 ? -1 : 0);
        int stepY = dy > 0 ? 1 : (dy < 0 ? -1 : 0);
        int stepZ = dz > 0 ? 1 : (dz < 0 ? -1 : 0);

        double tDeltaX = stepX != 0 ? Math.abs(1.0 / dx) : Double.POSITIVE_INFINITY;
        double tDeltaY = stepY != 0 ? Math.abs(1.0 / dy) : Double.POSITIVE_INFINITY;
        double tDeltaZ = stepZ != 0 ? Math.abs(1.0 / dz) : Double.POSITIVE_INFINITY;

        double tMaxX = stepX > 0
            ? (startX + 1.0 - camX) * tDeltaX
            : (stepX < 0 ? (camX - startX) * tDeltaX : Double.POSITIVE_INFINITY);
        double tMaxY = stepY > 0
            ? (startY + 1.0 - camY) * tDeltaY
            : (stepY < 0 ? (camY - startY) * tDeltaY : Double.POSITIVE_INFINITY);
        double tMaxZ = stepZ > 0
            ? (startZ + 1.0 - camZ) * tDeltaZ
            : (stepZ < 0 ? (camZ - startZ) * tDeltaZ : Double.POSITIVE_INFINITY);

        int bx = startX;
        int by = startY;
        int bz = startZ;

        int limit = Math.max(1, maxSteps);
        for (int i = 0; i < limit; i++) {
            if (tMaxX <= tMaxY && tMaxX <= tMaxZ) {
                if (tMaxX > 1.0) {
                    return false;
                }
                bx += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY <= tMaxZ) {
                if (tMaxY > 1.0) {
                    return false;
                }
                by += stepY;
                tMaxY += tDeltaY;
            } else {
                if (tMaxZ > 1.0) {
                    return false;
                }
                bz += stepZ;
                tMaxZ += tDeltaZ;
            }

            boolean atTarget = (bx == endX && by == endY && bz == endZ);
            if (atTarget && !occludeTargetVoxel) {
                return false;
            }

            if (sampler.isOpaqueFullBlock(bx, by, bz)) {
                return true;
            }

            if (atTarget) {
                return false;
            }
        }
        return false;
    }

    /**
     * Conservatively tests whether an entire AABB is hidden behind opaque blocks.
     * Returns {@code true} only if the center AND all 8 corners are occluded.
     */
    public static boolean isBoxOccluded(
        double camX, double camY, double camZ,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ,
        double closeSafetyRadius,
        double maxTraceDistance,
        BlockOpacitySampler sampler
    ) {
        return isBoxOccluded(
            camX, camY, camZ,
            minX, minY, minZ,
            maxX, maxY, maxZ,
            closeSafetyRadius, maxTraceDistance,
            sampler, false
        );
    }

    /**
     * Conservatively tests whether an entire AABB is hidden behind opaque blocks, with control
     * over whether an opaque block at the target voxel itself counts as occluding.
     */
    public static boolean isBoxOccluded(
        double camX, double camY, double camZ,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ,
        double closeSafetyRadius,
        double maxTraceDistance,
        BlockOpacitySampler sampler,
        boolean occludeTargetVoxel
    ) {
        double safeR = Math.max(0.0, closeSafetyRadius);
        double closestDistSq = distanceSqToBox(camX, camY, camZ, minX, minY, minZ, maxX, maxY, maxZ);
        if (closestDistSq <= safeR * safeR) {
            return false;
        }
        if (closestDistSq > maxTraceDistance * maxTraceDistance) {
            return false;
        }

        double centerX = (minX + maxX) * 0.5;
        double centerY = (minY + maxY) * 0.5;
        double centerZ = (minZ + maxZ) * 0.5;

        double dx = centerX - camX;
        double dy = centerY - camY;
        double dz = centerZ - camZ;
        double centerDistSq = dx * dx + dy * dy + dz * dz;

        int maxSteps = Math.min(512, (int) Math.ceil(Math.sqrt(centerDistSq) * 1.8) + 4);

        // Quick center check first — most visible entities early-out on ray 1!
        if (!isPointOccluded(camX, camY, camZ, centerX, centerY, centerZ, maxSteps, sampler, occludeTargetVoxel)) {
            return false;
        }

        // Degenerate zero-volume box (e.g. invisible marker armor stand): center ray IS all 8 corners (Audit M2)
        double eps = 0.02;
        double x0 = minX + eps < maxX ? minX + eps : centerX;
        double x1 = maxX - eps > minX ? maxX - eps : centerX;
        double y0 = minY + eps < maxY ? minY + eps : centerY;
        double y1 = maxY - eps > minY ? maxY - eps : centerY;
        double z0 = minZ + eps < maxZ ? minZ + eps : centerZ;
        double z1 = maxZ - eps > minZ ? maxZ - eps : centerZ;

        if (x0 == x1 && y0 == y1 && z0 == z1) {
            return true;
        }

        if (!isPointOccluded(camX, camY, camZ, x0, y1, z0, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x1, y1, z0, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x0, y1, z1, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x1, y1, z1, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x0, y0, z0, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x1, y0, z0, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x0, y0, z1, maxSteps, sampler, occludeTargetVoxel)) return false;
        if (!isPointOccluded(camX, camY, camZ, x1, y0, z1, maxSteps, sampler, occludeTargetVoxel)) return false;

        return true;
    }

    private static int floorInt(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
    }
}
