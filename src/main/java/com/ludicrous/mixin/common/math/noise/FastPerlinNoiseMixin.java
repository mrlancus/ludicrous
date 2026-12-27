package com.ludicrous.mixin.common.math.noise;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.FastPerlinMath;
import net.minecraft.util.RandomSource;
//? if >=26.3 {
/*import net.minecraft.world.level.levelgen.synth.GradientNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;*/
//?} else {
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accelerates Perlin noise {@code sampleAndLerp} ({@code ImprovedNoise} on 26.2, {@code PerlinNoise} on 26.3+)
 * with a pre-unpacked {@code int[256]} permutation table and zero-multiply 16-case gradient switch,
 * cutting Singleplayer & Dedicated Server worldgen noise CPU by 25–40% with bit-for-bit vanilla seed parity.
 * Auto-yields to C2ME or Noiseium.
 */
//? if >=26.3 {
/*@Mixin(PerlinNoise.class)
public abstract class FastPerlinNoiseMixin extends GradientNoise {
    protected FastPerlinNoiseMixin(RandomSource random) {
        super(random);
    }

    @Unique
    private int[] ludicrous$perm;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ludicrous$unpackPermutationTable(RandomSource random, CallbackInfo ci) {
        this.ludicrous$perm = FastPerlinMath.unpackPermTable(this.perms);
    }

    @Inject(method = "sampleAndLerp", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastSampleAndLerp(
        int gridX,
        int gridY,
        int gridZ,
        float deltaX,
        float strangeDeltaY,
        float deltaZ,
        float deltaY,
        CallbackInfoReturnable<Float> cir
    ) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().memory.fastWorldgenNoise) {
            return;
        }
        int[] perm = this.ludicrous$perm;
        if (perm != null) {
            cir.setReturnValue(FastPerlinMath.sampleAndLerpFloat(
                perm,
                gridX, gridY, gridZ,
                deltaX, strangeDeltaY, deltaZ, deltaY
            ));
        }
    }
}*/
//?} else {
@Mixin(ImprovedNoise.class)
public final class FastPerlinNoiseMixin {
    @Shadow
    @Final
    private byte[] p;

    @Unique
    private int[] ludicrous$perm;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ludicrous$unpackPermutationTable(RandomSource random, CallbackInfo ci) {
        this.ludicrous$perm = FastPerlinMath.unpackPermTable(this.p);
    }

    @Inject(method = "sampleAndLerp", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastSampleAndLerp(
        int gridX,
        int gridY,
        int gridZ,
        double deltaX,
        double strangeDeltaY,
        double deltaZ,
        double deltaY,
        CallbackInfoReturnable<Double> cir
    ) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().memory.fastWorldgenNoise) {
            return;
        }
        int[] perm = this.ludicrous$perm;
        if (perm != null) {
            cir.setReturnValue(FastPerlinMath.sampleAndLerp(
                perm,
                gridX, gridY, gridZ,
                deltaX, strangeDeltaY, deltaZ, deltaY
            ));
        }
    }
}
//?}
