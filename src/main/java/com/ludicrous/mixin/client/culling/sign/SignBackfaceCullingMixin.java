package com.ludicrous.mixin.client.culling.sign;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.FaceCullingMath;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Culls sign front or back text when viewed strictly from behind using each sign's exact
 * mounting plane center (computed inline with zero AABB/Vec3 allocation), preventing wall-sign
 * front text from ever being culled at close range (Audit H4). Auto-yields if MoreCulling is installed.
 */
@Mixin(AbstractSignRenderer.class)
public abstract class SignBackfaceCullingMixin<S extends SignRenderState> {
    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/level/block/entity/SignBlockEntity;Lnet/minecraft/client/renderer/blockentity/state/SignRenderState;FLnet/minecraft/world/phys/Vec3;Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
        at = @At("TAIL")
    )
    private void ludicrous$cullSignBackfaceText(
        SignBlockEntity sign,
        S state,
        float partialTick,
        Vec3 cameraPos,
        ModelFeatureRenderer.CrumblingOverlay crumblingOverlay,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.culling.cullSignBackfaces || cameraPos == null || sign == null) {
            return;
        }
        BlockState blockState = sign.getBlockState();
        if (!(blockState.getBlock() instanceof SignBlock signBlock)) {
            return;
        }

        BlockPos pos = sign.getBlockPos();
        double centerX = pos.getX() + 0.5;
        double centerZ = pos.getZ() + 0.5;
        if (blockState.getBlock() instanceof WallSignBlock && blockState.hasProperty(WallSignBlock.FACING)) {
            Direction facing = blockState.getValue(WallSignBlock.FACING);
            centerX -= facing.getStepX() * 0.4375;
            centerZ -= facing.getStepZ() * 0.4375;
        }
        float yRot = signBlock.getYRotationDegrees(blockState);

        if (state.frontText != null && FaceCullingMath.shouldCullSignFront(centerX, centerZ, yRot, cameraPos.x, cameraPos.z)) {
            state.frontText = null;
            LudicrousBootstrap.metrics().recordCulledBlockEntity();
        }
        if (state.backText != null && FaceCullingMath.shouldCullSignBack(centerX, centerZ, yRot, cameraPos.x, cameraPos.z)) {
            state.backText = null;
            LudicrousBootstrap.metrics().recordCulledBlockEntity();
        }
    }
}
