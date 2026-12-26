package com.ludicrous.mixin.server.tick.randomtick;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.server.tick.RandomTickSectionView;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Skips {@code PalettedContainer} bit-unpacking inside {@link ServerLevel#tickChunk} whenever the
 * section's lazily-built O(1) {@link RandomTickSectionView} bitmask proves the sampled coordinate
 * does not randomly tick. Preserves exact vanilla RNG calls and tick probabilities (Audit M3, H8).
 * Auto-yields if Lithium is installed.
 */
@Mixin(ServerLevel.class)
public final class ServerLevelRandomTickMixin {
    @Redirect(
        method = "tickChunk",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/chunk/LevelChunkSection;getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;"
        )
    )
    private BlockState ludicrous$fastCheckRandomTickBitmask(
        LevelChunkSection section,
        int localX,
        int localY,
        int localZ
    ) {
        if (LudicrousBootstrap.isMasterEnabled()
            && LudicrousBootstrap.config().server.randomTickSectionBitmasks
            && section instanceof RandomTickSectionView view
            && view.ludicrous$ensureRandomTickBitmaskReady()) {
            if (!view.ludicrous$mayRandomTickAt(localX, localY, localZ)) {
                LudicrousBootstrap.metrics().recordSkippedEmptyRandomTickSection();
                return Blocks.AIR.defaultBlockState();
            }
        }
        return section.getBlockState(localX, localY, localZ);
    }
}
