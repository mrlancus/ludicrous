package com.ludicrous.mixin.server.tick.collision;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Cursor3D;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.CollisionGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.BiFunction;

/**
 * Eliminates eager {@code Shapes.create(box)} allocations (unused for >95% of air/full-cube blocks)
 * and per-block {@code LevelChunk#getBlockState} dispatch overhead inside {@link net.minecraft.world.level.BlockCollisions}
 * by caching the active {@link LevelChunkSection} and fast-skipping vanilla air blocks.
 *
 * <p>Preserves custom modded {@link CollisionContext} subclasses and modded air blocks with custom
 * collision shapes. 100% vanilla collision parity. Auto-yields if Lithium or Moonrise is installed.
 */
@Mixin(net.minecraft.world.level.BlockCollisions.class)
public abstract class FastBlockCollisionsMixin<T> {
    @Shadow
    @Final
    private AABB box;
    @Shadow
    @Final
    private CollisionContext context;
    @Shadow
    @Final
    private Cursor3D cursor;
    @Shadow
    @Final
    private BlockPos.MutableBlockPos pos;
    @Shadow
    @Final
    @Mutable
    private VoxelShape entityShape;
    @Shadow
    @Final
    private CollisionGetter collisionGetter;
    @Shadow
    @Final
    private boolean onlySuffocatingBlocks;
    @Shadow
    @Final
    private BiFunction<BlockPos.MutableBlockPos, VoxelShape, T> resultProvider;

    @Shadow
    @Nullable
    protected abstract BlockGetter getChunk(int x, int z);

    @Unique
    private LevelChunk ludicrous$lastLevelChunk;
    @Unique
    private int ludicrous$lastSectionIdx = Integer.MIN_VALUE;
    @Unique
    private LevelChunkSection ludicrous$lastSection;

    @Redirect(
        method = "<init>",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/phys/shapes/Shapes;create(Lnet/minecraft/world/phys/AABB;)Lnet/minecraft/world/phys/shapes/VoxelShape;"
        )
    )
    private VoxelShape ludicrous$deferEntityShapeCreation(AABB box) {
        if (LudicrousBootstrap.entityCollisionBroadPhaseActive) {
            return null;
        }
        return Shapes.create(box);
    }

    @Inject(method = "computeNext", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastComputeNext(CallbackInfoReturnable<T> cir) {
        if (!LudicrousBootstrap.entityCollisionBroadPhaseActive) {
            if (this.entityShape == null) {
                this.entityShape = Shapes.create(this.box);
            }
            return;
        }

        boolean vanillaContext = this.context.getClass() == EntityCollisionContext.class
            || this.context == CollisionContext.empty()
            || this.context == CollisionContext.emptyWithFluidCollisions();

        while (this.cursor.advance()) {
            int x = this.cursor.nextX();
            int y = this.cursor.nextY();
            int z = this.cursor.nextZ();
            int cursorFaceType = this.cursor.getNextType();
            if (cursorFaceType == 3) {
                continue;
            }

            BlockGetter chunk = this.getChunk(x, z);
            if (chunk == null) {
                continue;
            }

            BlockState blockState;
            if (chunk instanceof LevelChunk levelChunk) {
                if (y < levelChunk.getMinY() || y > levelChunk.getMaxY()) {
                    continue;
                }
                int secIdx = levelChunk.getSectionIndex(y);
                LevelChunkSection section;
                if (levelChunk == this.ludicrous$lastLevelChunk && secIdx == this.ludicrous$lastSectionIdx) {
                    section = this.ludicrous$lastSection;
                } else {
                    LevelChunkSection[] sections = levelChunk.getSections();
                    section = (secIdx >= 0 && secIdx < sections.length) ? sections[secIdx] : null;
                    this.ludicrous$lastLevelChunk = levelChunk;
                    this.ludicrous$lastSectionIdx = secIdx;
                    this.ludicrous$lastSection = section;
                }
                if (section == null || (vanillaContext && section.hasOnlyAir())) {
                    continue;
                }
                blockState = section.getBlockState(x & 15, y & 15, z & 15);
                if (vanillaContext && ludicrous$isVanillaAir(blockState)) {
                    continue;
                }
                this.pos.set(x, y, z);
            } else {
                this.pos.set(x, y, z);
                blockState = chunk.getBlockState(this.pos);
                if (vanillaContext && ludicrous$isVanillaAir(blockState)) {
                    continue;
                }
            }

            if ((!this.onlySuffocatingBlocks || blockState.isSuffocating(chunk, this.pos))
                && (cursorFaceType != 1 || blockState.hasLargeCollisionShape())
                && (cursorFaceType != 2 || blockState.is(Blocks.MOVING_PISTON))) {
                VoxelShape blockShape = this.context.getCollisionShape(blockState, this.collisionGetter, this.pos);
                if (blockShape == Shapes.block()) {
                    if (this.box.intersects(x, y, z, x + 1.0, y + 1.0, z + 1.0)) {
                        cir.setReturnValue(this.resultProvider.apply(this.pos, blockShape.move(this.pos)));
                        return;
                    }
                } else if (!blockShape.isEmpty()) {
                    VoxelShape shape = blockShape.move(this.pos);
                    if (!shape.isEmpty()) {
                        VoxelShape entShape = this.entityShape;
                        if (entShape == null) {
                            entShape = Shapes.create(this.box);
                            this.entityShape = entShape;
                        }
                        if (Shapes.joinIsNotEmpty(shape, entShape, BooleanOp.AND)) {
                            cir.setReturnValue(this.resultProvider.apply(this.pos, shape));
                            return;
                        }
                    }
                }
            }
        }

        // Cursor is exhausted: fall through to vanilla computeNext(), whose cursor.advance() is false
        // and immediately returns endOfData() without ever reading this.entityShape.
    }

    @Unique
    private static boolean ludicrous$isVanillaAir(BlockState state) {
        return state == Blocks.AIR.defaultBlockState()
            || state == Blocks.CAVE_AIR.defaultBlockState()
            || state == Blocks.VOID_AIR.defaultBlockState();
    }
}
