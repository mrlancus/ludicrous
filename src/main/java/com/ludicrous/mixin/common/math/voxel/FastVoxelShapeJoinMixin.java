package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastVoxelShapeMath;
import com.ludicrous.common.math.SingleBoxShapeView;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O(1) zero-allocation single-box intersection fast path inside {@link Shapes#joinIsNotEmpty}
 * for {@link BooleanOp#AND}, bypassing 3 nested capturing lambdas and {@code IndexMerger}
 * allocations on entity-block collision checks. Auto-yields if Lithium is installed.
 */
@Mixin(Shapes.class)
public final class FastVoxelShapeJoinMixin {
    @Inject(method = "joinIsNotEmpty(Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/VoxelShape;Lnet/minecraft/world/phys/shapes/BooleanOp;)Z", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$fastJoinIsNotEmptyAnd(
        VoxelShape shapeA,
        VoxelShape shapeB,
        BooleanOp op,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (op != BooleanOp.AND
            || !LudicrousBootstrap.isMasterEnabled()
            || !LudicrousBootstrap.config().memory.fastVoxelShapeMath) {
            return;
        }
        if (shapeA instanceof SingleBoxShapeView viewA && shapeB instanceof SingleBoxShapeView viewB) {
            SingleBoxShapeView.SingleBoxBounds boundsA = viewA.ludicrous$getSingleBoxBounds();
            if (boundsA != null) {
                SingleBoxShapeView.SingleBoxBounds boundsB = viewB.ludicrous$getSingleBoxBounds();
                if (boundsB != null) {
                    cir.setReturnValue(FastVoxelShapeMath.boxesIntersect(boundsA, boundsB));
                }
            }
        }
    }
}
