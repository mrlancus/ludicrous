package com.ludicrous.mixin.common.lighting;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.lighting.FaceOcclusionCache;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

/**
 * Accelerates Minecraft 26.2's {@link LightEngine} on both Client and Singleplayer/Dedicated Server:
 * <ol>
 *   <li>O(1) {@code shapeOccludes} fast-path skipping {@code Shapes.faceShapeOccludes} completely
 *       for the >99% of block pairs that do not use dynamic occlusion shapes, plus a zero-allocation
 *       per-thread {@link FaceOcclusionCache} for slabs/stairs.</li>
 *   <li>Direct-mapped 16-slot (4x4 chunk neighborhood) {@code getChunk} cache replacing vanilla's
 *       thrashing 2-entry linear shift cache.</li>
 * </ol>
 * 100% vanilla light parity. Auto-yields if ScalableLux/Starlight/Phosphor is installed.
 */
@Mixin(LightEngine.class)
public abstract class FastLightEngineMixin {
    @Shadow
    @Final
    protected LightChunkGetter chunkSource;

    @Shadow
    public static VoxelShape getOcclusionShape(BlockState state, Direction direction) {
        throw new AssertionError();
    }

    @Unique
    private static final int LUDICROUS_CHUNK_CACHE_SIZE = 16;

    @Unique
    private final long[] ludicrous$chunkCacheKeys = new long[LUDICROUS_CHUNK_CACHE_SIZE];

    @Unique
    private final LightChunk[] ludicrous$chunkCacheValues = new LightChunk[LUDICROUS_CHUNK_CACHE_SIZE];

    @Unique
    private boolean ludicrous$chunkCacheInitialized;

    @Inject(method = "shapeOccludes", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastShapeOccludes(
        BlockState stateA,
        BlockState stateB,
        Direction direction,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().memory.fastLightEngine) {
            return;
        }
        // >99% of blocks (air, stone, dirt, wood, leaves, torches, water) have no custom occlusion shape
        if (!stateA.useShapeForLightOcclusion() && !stateB.useShapeForLightOcclusion()) {
            LudicrousBootstrap.metrics().recordLightEngineFastPath();
            cir.setReturnValue(false);
            return;
        }
        VoxelShape shapeA = getOcclusionShape(stateA, direction);
        VoxelShape shapeB = getOcclusionShape(stateB, direction.getOpposite());
        LudicrousBootstrap.metrics().recordLightEngineFastPath();
        cir.setReturnValue(FaceOcclusionCache.faceShapeOccludesCached(shapeA, shapeB));
    }

    @Inject(method = "getChunk", at = @At("HEAD"), cancellable = true)
    private void ludicrous$directMappedGetChunk(int chunkX, int chunkZ, CallbackInfoReturnable<LightChunk> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().memory.fastLightEngine) {
            return;
        }
        if (!this.ludicrous$chunkCacheInitialized) {
            Arrays.fill(this.ludicrous$chunkCacheKeys, Long.MAX_VALUE);
            this.ludicrous$chunkCacheInitialized = true;
        }
        long key = ChunkPos.pack(chunkX, chunkZ);
        int idx = (chunkX & 3) | ((chunkZ & 3) << 2);
        if (this.ludicrous$chunkCacheKeys[idx] == key) {
            cir.setReturnValue(this.ludicrous$chunkCacheValues[idx]);
            return;
        }
        LightChunk chunk = this.chunkSource.getChunkForLighting(chunkX, chunkZ);
        this.ludicrous$chunkCacheKeys[idx] = key;
        this.ludicrous$chunkCacheValues[idx] = chunk;
        cir.setReturnValue(chunk);
    }

    @Inject(method = "clearChunkCache", at = @At("TAIL"))
    private void ludicrous$clearDirectMappedChunkCache(CallbackInfo ci) {
        if (this.ludicrous$chunkCacheInitialized) {
            Arrays.fill(this.ludicrous$chunkCacheKeys, Long.MAX_VALUE);
            Arrays.fill(this.ludicrous$chunkCacheValues, null);
        }
    }
}
