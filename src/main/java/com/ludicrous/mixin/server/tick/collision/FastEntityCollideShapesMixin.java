package com.ludicrous.mixin.server.tick.collision;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Eliminates up to 3 intermediate {@code Vec3} and 3 redundant {@code AABB#move} allocations per
 * entity movement collision inside {@link Entity#collideWithShapes} using primitive {@code (dx, dy, dz)}
 * tracking in exact vanilla {@link Direction#axisStepOrder} order.
 *
 * <p>100% bit-exact collision parity. Auto-yields if Lithium or Moonrise is installed.
 */
@Mixin(Entity.class)
public abstract class FastEntityCollideShapesMixin {
    @Inject(method = "collideWithShapes", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$zeroAllocCollideWithShapes(
        Vec3 movement,
        AABB boundingBox,
        List<VoxelShape> shapes,
        CallbackInfoReturnable<Vec3> cir
    ) {
        if (!LudicrousBootstrap.entityCollisionBroadPhaseActive) {
            return;
        }
        if (shapes.isEmpty()) {
            cir.setReturnValue(movement);
            return;
        }

        double mx = movement.x;
        double my = movement.y;
        double mz = movement.z;
        double dx = 0.0;
        double dy = 0.0;
        double dz = 0.0;
        AABB currentBox = boundingBox;

        // Exact match for Direction.axisStepOrder(movement): Math.abs(mx) < Math.abs(mz) ? YZX : YXZ
        boolean zFirst = Math.abs(mx) < Math.abs(mz);
        if (my != 0.0) {
            dy = Shapes.collide(Direction.Axis.Y, currentBox, shapes, my);
            if (dy != 0.0 && (mx != 0.0 || mz != 0.0)) {
                currentBox = currentBox.move(0.0, dy, 0.0);
            }
        }
        if (!zFirst) {
            if (mx != 0.0) {
                dx = Shapes.collide(Direction.Axis.X, currentBox, shapes, mx);
                if (dx != 0.0 && mz != 0.0) {
                    currentBox = currentBox.move(dx, 0.0, 0.0);
                }
            }
            if (mz != 0.0) {
                dz = Shapes.collide(Direction.Axis.Z, currentBox, shapes, mz);
            }
        } else {
            if (mz != 0.0) {
                dz = Shapes.collide(Direction.Axis.Z, currentBox, shapes, mz);
                if (dz != 0.0 && mx != 0.0) {
                    currentBox = currentBox.move(0.0, 0.0, dz);
                }
            }
            if (mx != 0.0) {
                dx = Shapes.collide(Direction.Axis.X, currentBox, shapes, mx);
            }
        }

        if (dx == mx && dy == my && dz == mz) {
            cir.setReturnValue(movement);
        } else if (dx == 0.0 && dy == 0.0 && dz == 0.0) {
            cir.setReturnValue(Vec3.ZERO);
        } else {
            cir.setReturnValue(new Vec3(dx, dy, dz));
        }
    }
}
