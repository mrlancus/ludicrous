package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.common.math.FastVoxelShapeMath;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fast-path collision solver for single-AABB {@link VoxelShape}s (full cubes, slabs, carpets, etc.).
 * Produces bit-for-bit identical vanilla collision results while bypassing {@code AxisCycle},
 * binary searches, and nested 3D loops. Auto-yields if Lithium is installed.
 */
@Mixin(VoxelShape.class)
public abstract class VoxelShapeFastCollideMixin {
    @Shadow
    @Final
    protected DiscreteVoxelShape shape;

    @Shadow
    public abstract double min(Direction.Axis axis);

    @Shadow
    public abstract double max(Direction.Axis axis);

    /** 0 = unclassified, 1 = verified single-box, -1 = empty or multi-cell complex shape. */
    @Unique
    private byte ludicrous$singleBoxState;
    @Unique
    private double ludicrous$minX, ludicrous$minY, ludicrous$minZ;
    @Unique
    private double ludicrous$maxX, ludicrous$maxY, ludicrous$maxZ;

    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastCollideSingleBox(
        Direction.Axis axis,
        AABB entityBox,
        double maxDist,
        CallbackInfoReturnable<Double> cir
    ) {
        byte state = this.ludicrous$singleBoxState;
        if (state == 0) {
            if (FastVoxelShapeMath.isSingleFilledCell(this.shape)) {
                this.ludicrous$minX = this.min(Direction.Axis.X);
                this.ludicrous$minY = this.min(Direction.Axis.Y);
                this.ludicrous$minZ = this.min(Direction.Axis.Z);
                this.ludicrous$maxX = this.max(Direction.Axis.X);
                this.ludicrous$maxY = this.max(Direction.Axis.Y);
                this.ludicrous$maxZ = this.max(Direction.Axis.Z);
                this.ludicrous$singleBoxState = 1;
                state = 1;
            } else {
                this.ludicrous$singleBoxState = -1;
                return;
            }
        }
        if (state == 1) {
            cir.setReturnValue(FastVoxelShapeMath.collideSingleBox(
                axis,
                this.ludicrous$minX, this.ludicrous$minY, this.ludicrous$minZ,
                this.ludicrous$maxX, this.ludicrous$maxY, this.ludicrous$maxZ,
                entityBox,
                maxDist
            ));
        }
    }
}
