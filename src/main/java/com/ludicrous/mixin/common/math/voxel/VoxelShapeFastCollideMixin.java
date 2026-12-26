package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastVoxelShapeMath;
import com.ludicrous.common.math.SingleBoxShapeView;
import com.ludicrous.config.LudicrousConfig;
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
 * Thread-safe fast-path collision solver for single-AABB {@link VoxelShape}s (full cubes, slabs,
 * carpets, etc.). Uses a single {@code volatile} immutable {@link SingleBoxBounds} reference so
 * shared singleton shapes never experience torn reads across client/server threads (Audit C4).
 * Auto-yields if Lithium is installed.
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

    /**
     * {@code null} = unclassified, {@link SingleBoxBounds#COMPLEX} = empty/multi-cell,
     * otherwise safely-published immutable single-box bounds.
     */
    @Unique
    private volatile SingleBoxBounds ludicrous$singleBoxBounds;

    @Override
    public SingleBoxBounds ludicrous$getSingleBoxBounds() {
        SingleBoxBounds bounds = this.ludicrous$singleBoxBounds;
        if (bounds == null) {
            if (FastVoxelShapeMath.isSingleFilledCell(this.shape)) {
                bounds = new SingleBoxBounds(
                    this.min(Direction.Axis.X),
                    this.min(Direction.Axis.Y),
                    this.min(Direction.Axis.Z),
                    this.max(Direction.Axis.X),
                    this.max(Direction.Axis.Y),
                    this.max(Direction.Axis.Z)
                );
            } else {
                bounds = SingleBoxBounds.COMPLEX;
            }
            this.ludicrous$singleBoxBounds = bounds;
        }
        return bounds.isComplex() ? null : bounds;
    }

    @Inject(method = "collide", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastCollideSingleBox(
        Direction.Axis axis,
        AABB entityBox,
        double maxDist,
        CallbackInfoReturnable<Double> cir
    ) {
        if (!LudicrousBootstrap.isMasterEnabled()) {
            return;
        }
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.memory.fastVoxelShapeMath) {
            return;
        }
        SingleBoxBounds bounds = this.ludicrous$getSingleBoxBounds();
        if (bounds != null) {
            cir.setReturnValue(FastVoxelShapeMath.collideSingleBox(
                axis,
                bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ(),
                entityBox,
                maxDist
            ));
        }
    }
}
