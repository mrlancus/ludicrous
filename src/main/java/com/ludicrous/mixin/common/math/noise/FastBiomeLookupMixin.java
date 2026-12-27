package com.ludicrous.mixin.common.math.noise;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastBiomeLookupMath;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
//? if >=26.3 {
/*import net.minecraft.world.level.biome.BiomeResolver;*/
//?}
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accelerates {@link BiomeManager#getBiome} using shared-prefix unrolled Voronoi math
 * with zero {@code Math.floorMod} divisions and bit-for-bit vanilla seed parity.
 * Auto-yields to Lithium, C2ME, or Noiseium.
 */
@Mixin(BiomeManager.class)
public final class FastBiomeLookupMixin {
    @Shadow
    @Final
    //? if >=26.3 {
    /*private BiomeResolver noiseBiomeSource;*/
    //?} else {
    private BiomeManager.NoiseBiomeSource noiseBiomeSource;
    //?}

    @Shadow
    @Final
    private long biomeZoomSeed;

    //? if >=26.3 {
    /*@Inject(method = "getBiome(III)Lnet/minecraft/core/Holder;", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastGetBiome(int bx, int by, int bz, CallbackInfoReturnable<Holder<Biome>> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().memory.fastWorldgenNoise) {
            return;
        }
        int bestIdx = FastBiomeLookupMath.selectCornerIndex(this.biomeZoomSeed, bx, by, bz);

        int qx = ((bx - 2) >> 2) + ((bestIdx & 4) >>> 2);
        int qy = ((by - 2) >> 2) + ((bestIdx & 2) >>> 1);
        int qz = ((bz - 2) >> 2) + (bestIdx & 1);
        cir.setReturnValue(this.noiseBiomeSource.getNoiseBiome(qx, qy, qz));
    }*/
    //?} else {
    @Inject(method = "getBiome", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastGetBiome(BlockPos pos, CallbackInfoReturnable<Holder<Biome>> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().memory.fastWorldgenNoise) {
            return;
        }
        int bx = pos.getX();
        int by = pos.getY();
        int bz = pos.getZ();
        int bestIdx = FastBiomeLookupMath.selectCornerIndex(this.biomeZoomSeed, bx, by, bz);

        int qx = ((bx - 2) >> 2) + ((bestIdx & 4) >>> 2);
        int qy = ((by - 2) >> 2) + ((bestIdx & 2) >>> 1);
        int qz = ((bz - 2) >> 2) + (bestIdx & 1);
        cir.setReturnValue(this.noiseBiomeSource.getNoiseBiome(qx, qy, qz));
    }
    //?}
}
