package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastVoxelShapeMath;
import com.ludicrous.common.math.SingleBoxShapeView;
import net.minecraft.core.Direction;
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
 * allocations on entity-block collision checks. Auto-yields if Lithium or Moonrise is installed.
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
        if (op != BooleanOp.AND || !LudicrousBootstrap.fastVoxelMathActive) {
            return;
        }
        // Preserve exact vanilla parity for shapeA == shapeB (including narrow boxes <= 1e-7 wide!)
        if (shapeA == shapeB) {
            cir.setReturnValue(!shapeA.isEmpty());
            return;
        }
        if (shapeA instanceof SingleBoxShapeView viewA
            && shapeB instanceof SingleBoxShapeView viewB
            && viewA.ludicrous$isSingleBox()
            && viewB.ludicrous$isSingleBox()) {
            cir.setReturnValue(FastVoxelShapeMath.boxesIntersect(
                viewA.ludicrous$singleMin(Direction.Axis.X), viewA.ludicrous$singleMin(Direction.Axis.Y), viewA.ludicrous$singleMin(Direction.Axis.Z),
                viewA.ludicrous$singleMax(Direction.Axis.X), viewA.ludicrous$singleMax(Direction.Axis.Y), viewA.ludicrous$singleMax(Direction.Axis.Z),
                viewB.ludicrous$singleMin(Direction.Axis.X), viewB.ludicrous$singleMin(Direction.Axis.Y), viewB.ludicrous$singleMin(Direction.Axis.Z),
                viewB.ludicrous$singleMax(Direction.Axis.X), viewB.ludicrous$singleMax(Direction.Axis.Y), viewB.ludicrous$singleMax(Direction.Axis.Z)
            ));
        }
    }
}
