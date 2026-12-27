package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastVoxelShapeMath;
import com.ludicrous.common.math.SingleBoxShapeView;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zero-allocation fast-path collision solver for single-AABB {@link VoxelShape}s (full cubes,
 * slabs, carpets, etc.). Reads immutable bounds directly onto stack locals so short-lived
 * {@code blockShape.move(pos)} shapes incur zero heap allocation and zero volatile writes.
 * Auto-yields if Lithium or Moonrise is installed.
 */
@Mixin(VoxelShape.class)
public abstract class VoxelShapeFastCollideMixin implements SingleBoxShapeView {
    @Shadow
    @Final
    protected DiscreteVoxelShape shape;

    @Shadow
    public abstract double min(Direction.Axis axis);

    @Shadow
    public abstract double max(Direction.Axis axis);

    @Override
    public boolean ludicrous$isSingleBox() {
        return FastVoxelShapeMath.isSingleFilledCell(this.shape);
    }

    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastCollideSingleBox(
        Direction.Axis axis,
        AABB entityBox,
        double maxDist,
        CallbackInfoReturnable<Double> cir
    ) {
        if (!LudicrousBootstrap.fastVoxelMathActive) {
            return;
        }
        if (FastVoxelShapeMath.isSingleFilledCell(this.shape)) {
            cir.setReturnValue(FastVoxelShapeMath.collideSingleBox(
                axis,
                this.min(Direction.Axis.X),
                this.min(Direction.Axis.Y),
                this.min(Direction.Axis.Z),
                this.max(Direction.Axis.X),
                this.max(Direction.Axis.Y),
                this.max(Direction.Axis.Z),
                entityBox,
                maxDist
            ));
        }
    }
}
