package com.ludicrous.mixin.client.culling.particle;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates {@code BlockPos.containing(x, y, z)} allocation on every particle every frame
 * inside {@link Particle#getLightCoords} using a reusable render-thread {@link BlockPos.MutableBlockPos}.
 */
@Mixin(Particle.class)
public abstract class FastParticleLightMixin {
    @Unique
    private static final BlockPos.MutableBlockPos LUDICROUS_LIGHT_POS = new BlockPos.MutableBlockPos();

    @Shadow
    @Final
    protected ClientLevel level;
    @Shadow
    protected double x;
    @Shadow
    protected double y;
    @Shadow
    protected double z;

    @Inject(method = "getLightCoords", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocParticleLight(float partialTick, CallbackInfoReturnable<Integer> cir) {
        if (!LudicrousBootstrap.particleOcclusionActive) {
            return;
        }
        int bx = Mth.floor(this.x);
        int by = Mth.floor(this.y);
        int bz = Mth.floor(this.z);
        if (this.level.getChunkSource().getChunkNow(bx >> 4, bz >> 4) != null) {
            BlockPos pos;
            if (RenderSystem.isOnRenderThread()) {
                LUDICROUS_LIGHT_POS.set(bx, by, bz);
                pos = LUDICROUS_LIGHT_POS;
            } else {
                pos = new BlockPos(bx, by, bz);
            }
            cir.setReturnValue(LightCoordsUtil.getLightCoords(this.level, pos));
        } else {
            cir.setReturnValue(15728640);
        }
    }
}
