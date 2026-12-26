package com.ludicrous.mixin.server.tick.collision;

import com.google.common.collect.ImmutableList;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.level.EntityGetter;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.function.Predicate;

/**
 * Low-allocation entity collision broad-phase for {@link EntityGetter#getEntityCollisions},
 * avoiding composed predicate allocations and {@code ImmutableList.Builder} overhead for 0- and
 * 1-entity collision results while preserving 100% vanilla collision results (Audit H8).
 * Auto-yields if Lithium is installed.
 */
@Mixin(EntityGetter.class)
public interface EntityCollisionBroadPhaseMixin {
    @Shadow
    List<Entity> getEntities(Entity except, AABB box, Predicate<? super Entity> predicate);

    @Inject(method = "getEntityCollisions", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastGetEntityCollisions(
        Entity entity,
        AABB box,
        CallbackInfoReturnable<List<VoxelShape>> cir
    ) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().server.chunkSliceCollisionBroadPhase) {
            return;
        }
        if (box.getSize() < 1.0E-7) {
            cir.setReturnValue(List.of());
            return;
        }

        Predicate<Entity> filter = entity == null
            ? EntitySelector.CAN_BE_COLLIDED_WITH
            : candidate -> !candidate.isSpectator() && entity.canCollideWith(candidate);

        List<Entity> colliding = this.getEntities(entity, box.inflate(1.0E-7), filter);
        int size = colliding.size();
        if (size == 0) {
            cir.setReturnValue(List.of());
            return;
        }
        if (size == 1) {
            cir.setReturnValue(List.of(Shapes.create(colliding.get(0).getBoundingBox())));
            return;
        }

        ImmutableList.Builder<VoxelShape> builder = ImmutableList.builderWithExpectedSize(size);
        for (int i = 0; i < size; i++) {
            builder.add(Shapes.create(colliding.get(i).getBoundingBox()));
        }
        cir.setReturnValue(builder.build());
    }
}
