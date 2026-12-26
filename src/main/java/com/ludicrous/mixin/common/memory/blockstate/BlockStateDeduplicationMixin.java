package com.ludicrous.mixin.common.memory.blockstate;

import com.ludicrous.common.memory.BlockStateDeduplicator;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Deduplicates immutable {@link BlockBehaviour.BlockStateBase.Cache} objects and per-face
 * {@code occlusionShapesByFace} arrays across all registered block states (Client + Server).
 * Auto-yields if FerriteCore is installed.
 */
@Mixin(BlockBehaviour.BlockStateBase.class)
public abstract class BlockStateDeduplicationMixin {
    @Shadow
    private BlockBehaviour.BlockStateBase.Cache cache;

    @Shadow
    private VoxelShape[] occlusionShapesByFace;

    @Inject(method = "initCache", at = @At("TAIL"))
    private void ludicrous$deduplicateImmutableCaches(CallbackInfo ci) {
        if (this.cache != null) {
            this.cache = BlockStateDeduplicator.deduplicateCache(this.cache);
        }
        if (this.occlusionShapesByFace != null && this.occlusionShapesByFace.length > 0) {
            this.occlusionShapesByFace = BlockStateDeduplicator.deduplicateOcclusionArray(this.occlusionShapesByFace);
        }
    }
}
