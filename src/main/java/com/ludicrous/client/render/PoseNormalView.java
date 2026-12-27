package com.ludicrous.client.render;

/**
 * Duck-interface implemented by {@code PoseStackPoseViewMixin} allowing zero-allocation
 * scalar normal transformation in {@code ZeroAllocVertexConsumerMixin} and {@code ModelPartCubeFastCompileMixin}.
 */
public interface PoseNormalView {
    boolean ludicrous$hasTrustedNormals();
}
