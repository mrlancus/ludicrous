package com.ludicrous.mixin.client.culling.befrustum;

import com.ludicrous.client.culling.FrustumAabbView;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes {@link Frustum#cubeInFrustum(double, double, double, double, double, double)} via
 * {@link FrustumAabbView} with zero {@code AABB} allocation.
 */
@Mixin(Frustum.class)
public abstract class FrustumAabbMixin implements FrustumAabbView {
    @Shadow
    private int cubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        throw new AssertionError();
    }

    @Override
    public boolean ludicrous$isBoxInFrustum(
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
        int result = this.cubeInFrustum(minX, minY, minZ, maxX, maxY, maxZ);
        // Matches vanilla Frustum#isVisible: FrustumIntersection.INSIDE (-2) or INTERSECT (-1)
        return result == -2 || result == -1;
    }
}
