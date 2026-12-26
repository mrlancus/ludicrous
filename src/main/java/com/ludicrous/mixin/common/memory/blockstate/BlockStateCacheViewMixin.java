package com.ludicrous.mixin.common.memory.blockstate;

import com.ludicrous.common.memory.BlockStateCacheView;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * Exposes immutable {@link BlockBehaviour.BlockStateBase.Cache} fields via {@link BlockStateCacheView}
 * for zero-reflection canonicalization.
 */
@Mixin(BlockBehaviour.BlockStateBase.Cache.class)
public final class BlockStateCacheViewMixin implements BlockStateCacheView {
    @Shadow
    @Final
    public VoxelShape collisionShape;

    @Shadow
    @Final
    public boolean largeCollisionShape;

    @Shadow
    @Final
    public boolean isCollisionShapeFullBlock;

    @Shadow
    @Final
    private boolean[] faceSturdy;

    @Override
    public VoxelShape ludicrous$collisionShape() {
        return this.collisionShape;
    }

    @Override
    public boolean ludicrous$largeCollisionShape() {
        return this.largeCollisionShape;
    }

    @Override
    public boolean ludicrous$isCollisionShapeFullBlock() {
        return this.isCollisionShapeFullBlock;
    }

    @Override
    public boolean[] ludicrous$faceSturdy() {
        return this.faceSturdy;
    }
}
