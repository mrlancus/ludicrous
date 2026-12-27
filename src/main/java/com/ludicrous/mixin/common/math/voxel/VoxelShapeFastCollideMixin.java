package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastVoxelShapeMath;
import com.ludicrous.common.math.SingleBoxShapeView;
import it.unimi.dsi.fastutil.doubles.DoubleList;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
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
 * slabs, carpets, etc.).
 *
 * <p>Avoids calling {@link VoxelShape#min}/{@link VoxelShape#max} on {@link CubeVoxelShape}
 * (including {@code Shapes.block()}), which in vanilla allocates 6 {@code CubePointRange} heap
 * objects per call. Auto-yields if Lithium or Moonrise is installed.
 */
@Mixin(VoxelShape.class)
public abstract class VoxelShapeFastCollideMixin implements SingleBoxShapeView {
    @Shadow
    @Final
    protected DiscreteVoxelShape shape;

    @Shadow
    public abstract DoubleList getCoords(Direction.Axis axis);

    @Override
    public boolean ludicrous$isSingleBox() {
        return FastVoxelShapeMath.isSingleFilledCell(this.shape);
    }

    @Override
    public double ludicrous$singleMin(Direction.Axis axis) {
        if ((Object) this instanceof CubeVoxelShape) {
            return 0.0;
        }
        return this.getCoords(axis).getDouble(0);
    }

    @Override
    public double ludicrous$singleMax(Direction.Axis axis) {
        if ((Object) this instanceof CubeVoxelShape) {
            return 1.0;
        }
        return this.getCoords(axis).getDouble(1);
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
            if ((Object) this instanceof CubeVoxelShape) {
                cir.setReturnValue(FastVoxelShapeMath.collideSingleBox(
                    axis,
                    0.0, 0.0, 0.0,
                    1.0, 1.0, 1.0,
                    entityBox,
                    maxDist
                ));
            } else {
                DoubleList xs = this.getCoords(Direction.Axis.X);
                DoubleList ys = this.getCoords(Direction.Axis.Y);
                DoubleList zs = this.getCoords(Direction.Axis.Z);
                cir.setReturnValue(FastVoxelShapeMath.collideSingleBox(
                    axis,
                    xs.getDouble(0), ys.getDouble(0), zs.getDouble(0),
                    xs.getDouble(1), ys.getDouble(1), zs.getDouble(1),
                    entityBox,
                    maxDist
                ));
            }
        }
    }
}
