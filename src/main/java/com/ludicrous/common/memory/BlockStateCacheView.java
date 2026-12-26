package com.ludicrous.common.memory;

import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Duck interface implemented on {@code BlockBehaviour.BlockStateBase.Cache} via mixin
 * to read its immutable fields cleanly without reflection or access wideners.
 */
public interface BlockStateCacheView {
    VoxelShape ludicrous$collisionShape();

    boolean ludicrous$largeCollisionShape();

    boolean ludicrous$isCollisionShapeFullBlock();

    boolean[] ludicrous$faceSturdy();
}
