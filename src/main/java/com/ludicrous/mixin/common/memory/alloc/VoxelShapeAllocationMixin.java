package com.ludicrous.mixin.common.memory.alloc;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates repeated short-lived {@link AABB} and identity-translation allocations on immutable
 * {@link VoxelShape} instances across client render/collision and server tick loops.
 * Startup-gated via {@code HOT_PATH_ALLOCATION_CUTS} (auto-yields to Lithium).
 */
@Mixin(VoxelShape.class)
public abstract class VoxelShapeAllocationMixin {
    @Shadow
    public abstract boolean isEmpty();

    @Unique
    private AABB ludicrous$cachedBounds;

    @Inject(method = "bounds", at = @At("HEAD"), cancellable = true)
    private void ludicrous$returnCachedBounds(CallbackInfoReturnable<AABB> cir) {
        AABB cached = this.ludicrous$cachedBounds;
        if (cached != null) {
            cir.setReturnValue(cached);
        }
    }

    @Inject(method = "bounds", at = @At("RETURN"))
    private void ludicrous$storeCachedBounds(CallbackInfoReturnable<AABB> cir) {
        if (this.ludicrous$cachedBounds == null) {
            this.ludicrous$cachedBounds = cir.getReturnValue();
        }
    }

    @Inject(method = "move(DDD)Lnet/minecraft/world/phys/shapes/VoxelShape;", at = @At("HEAD"), cancellable = true)
    private void ludicrous$shortCircuitZeroMove(double dx, double dy, double dz, CallbackInfoReturnable<VoxelShape> cir) {
        if (dx == 0.0 && dy == 0.0 && dz == 0.0) {
            // Match vanilla: empty non-singleton shapes (e.g. empty SliceShape) still normalize to Shapes.empty()
            cir.setReturnValue(this.isEmpty() ? Shapes.empty() : (VoxelShape) (Object) this);
        }
    }
}
