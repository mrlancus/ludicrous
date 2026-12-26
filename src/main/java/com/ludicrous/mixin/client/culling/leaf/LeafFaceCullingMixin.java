package com.ludicrous.mixin.client.culling.leaf;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.FaceCullingMath;
import com.ludicrous.config.LeafCullingMode;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only interior leaf-face culling via {@link LeavesBlock#skipRendering}, cutting GPU
 * fragment overdraw drastically in dense forests (works seamlessly with both vanilla and Sodium).
 * Auto-yields if MoreCulling is installed.
 */
@Mixin(LeavesBlock.class)
public abstract class LeafFaceCullingMixin {
    @Inject(method = "skipRendering", at = @At("RETURN"), cancellable = true)
    private void ludicrous$cullInteriorLeafFaces(
        BlockState state,
        BlockState adjacentState,
        Direction direction,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (cir.getReturnValueZ()) {
            return;
        }
        LudicrousConfig cfg = LudicrousBootstrap.config();
        LeafCullingMode mode = cfg.culling.leafCullingMode;
        if (!cfg.general.masterEnabled || mode == LeafCullingMode.OFF) {
            return;
        }
        if (!(adjacentState.getBlock() instanceof LeavesBlock)) {
            return;
        }

        int stateDist = state.hasProperty(LeavesBlock.DISTANCE) ? state.getValue(LeavesBlock.DISTANCE) : 1;
        int adjDist = adjacentState.hasProperty(LeavesBlock.DISTANCE) ? adjacentState.getValue(LeavesBlock.DISTANCE) : 1;

        if (FaceCullingMath.shouldSkipAdjacentLeafFace(mode, direction, stateDist, adjDist)) {
            cir.setReturnValue(true);
        }
    }
}
