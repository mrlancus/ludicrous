package com.ludicrous.client.culling;

/**
 * Client-only duck interface on {@code Frustum} providing zero-allocation primitive AABB
 * visibility tests (without constructing temporary {@code AABB} or {@code BoundingBox} objects).
 */
public interface FrustumAabbView {
    boolean ludicrous$isBoxInFrustum(
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    );
}
