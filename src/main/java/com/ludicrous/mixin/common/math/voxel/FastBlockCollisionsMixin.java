package com.ludicrous.mixin.common.math.voxel;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Short-circuits {@code CollisionContext#getCollisionShape} inside {@link BlockCollisions#computeNext}
 * for air blocks (which account for the majority of voxels inside any entity's movement bounding box).
 * Auto-yields if Lithium is installed.
 */
@Mixin(BlockCollisions.class)
public final class FastBlockCollisionsMixin {
    @Redirect(
        method = "computeNext",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/phys/shapes/CollisionContext;getCollisionShape(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/CollisionGetter;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
        )
    )
    private VoxelShape ludicrous$skipAirCollisionShape(
        CollisionContext context,
        BlockState state,
        CollisionGetter getter,
        BlockPos pos
    ) {
        if (state.isAir()
            && LudicrousBootstrap.isMasterEnabled()
            && LudicrousBootstrap.config().memory.fastVoxelShapeMath) {
            return Shapes.empty();
        }
        return context.getCollisionShape(state, getter, pos);
    }
}
