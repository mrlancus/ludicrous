package com.ludicrous.mixin.client.render.entity;

import com.ludicrous.client.render.PoseNormalView;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes {@code PoseStack.Pose#trustedNormals} via {@link PoseNormalView} so vertex and model-cube
 * mixins can transform normals purely in scalar registers with zero {@code Vector3f} allocations.
 */
@Mixin(PoseStack.Pose.class)
public final class PoseStackPoseViewMixin implements PoseNormalView {
    @Shadow
    private boolean trustedNormals;

    @Override
    public boolean ludicrous$hasTrustedNormals() {
        return this.trustedNormals;
    }
}
