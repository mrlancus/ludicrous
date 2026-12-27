package com.ludicrous.common.math;

import net.minecraft.util.RandomSource;
//? if >=26.3 {
/*import net.minecraft.world.level.levelgen.synth.GradientNoise;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;*/
//?} else {
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
//?}
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies bit-for-bit IEEE-754 parity of {@link FastPerlinMath} against vanilla
 * Perlin noise ({@code ImprovedNoise} on 26.2, {@code PerlinNoise} on 26.3+) across 50,000+ random samples.
 */
class FastPerlinMathParityTest {
    //? if >=26.3 {
    /*private static final class VanillaGradientAccess extends PerlinNoise {
        private VanillaGradientAccess() {
            super(RandomSource.create(0L));
        }

        static float dotHashFloat(int hash, float x, float y, float z) {
            return GradientNoise.gradDot(hash, x, y, z);
        }
    }

    @Test
    void gradDotFloatMatchesVanillaGradientNoiseBitForBit() {
        Random rng = new Random(0xC0FFEE42L);
        for (int i = 0; i < 10_000; i++) {
            float x = rng.nextFloat() * 2.0f - 1.0f;
            float y = rng.nextFloat() * 2.0f - 1.0f;
            float z = rng.nextFloat() * 2.0f - 1.0f;
            for (int hash = 0; hash < 256; hash++) {
                float expected = VanillaGradientAccess.dotHashFloat(hash, x, y, z);
                float actual = FastPerlinMath.gradDotFloat(hash, x, y, z);
                assertEquals(expected, actual, 0.0f,
                    "Mismatch for hash=" + hash + " xyz=(" + x + "," + y + "," + z + ")");
            }
        }
    }

    @Test
    void sampleAndLerpFloatMatchesVanillaPerlinNoiseAcross50000Samples() throws Exception {
        PerlinNoise noise = new PerlinNoise(RandomSource.create(123456789L));
        Field pField = GradientNoise.class.getDeclaredField("perms");
        pField.setAccessible(true);
        byte[] rawP = (byte[]) pField.get(noise);
        int[] unpacked = FastPerlinMath.unpackPermTable(rawP);

        Method vanillaSample = PerlinNoise.class.getDeclaredMethod(
            "sampleAndLerp", int.class, int.class, int.class,
            float.class, float.class, float.class, float.class
        );
        vanillaSample.setAccessible(true);

        Random rng = new Random(987654321L);
        for (int i = 0; i < 50_000; i++) {
            int gx = rng.nextInt(10_000) - 5_000;
            int gy = rng.nextInt(10_000) - 5_000;
            int gz = rng.nextInt(10_000) - 5_000;
            float dx = rng.nextFloat();
            float sdy = rng.nextFloat();
            float dz = rng.nextFloat();
            float dy = rng.nextFloat();

            float expected = (float) vanillaSample.invoke(noise, gx, gy, gz, dx, sdy, dz, dy);
            float actual = FastPerlinMath.sampleAndLerpFloat(unpacked, gx, gy, gz, dx, sdy, dz, dy);
            assertEquals(expected, actual, 0.0f, "Perlin 26.3 mismatch at iteration " + i);
        }
    }*/
    //?} else {
    private static final class VanillaSimplexAccess extends SimplexNoise {
        private VanillaSimplexAccess() {
            super(RandomSource.create(0L));
        }

        static double dotHash(int hash, double x, double y, double z) {
            return SimplexNoise.dot(SimplexNoise.GRADIENT[hash & 15], x, y, z);
        }
    }

    @Test
    void gradDotMatchesVanillaSimplexGradientBitForBit() {
        Random rng = new Random(0xC0FFEE42L);
        for (int i = 0; i < 10_000; i++) {
            double x = rng.nextDouble() * 2.0 - 1.0;
            double y = rng.nextDouble() * 2.0 - 1.0;
            double z = rng.nextDouble() * 2.0 - 1.0;
            for (int hash = 0; hash < 256; hash++) {
                double expected = VanillaSimplexAccess.dotHash(hash, x, y, z);
                double actual = FastPerlinMath.gradDot(hash, x, y, z);
                assertEquals(expected, actual, 0.0,
                    "Mismatch for hash=" + hash + " xyz=(" + x + "," + y + "," + z + ")");
            }
        }
    }

    @Test
    void sampleAndLerpMatchesVanillaImprovedNoiseAcross50000Samples() throws Exception {
        ImprovedNoise noise = new ImprovedNoise(RandomSource.create(123456789L));
        Field pField = ImprovedNoise.class.getDeclaredField("p");
        pField.setAccessible(true);
        byte[] rawP = (byte[]) pField.get(noise);
        int[] unpacked = FastPerlinMath.unpackPermTable(rawP);

        Method vanillaSample = ImprovedNoise.class.getDeclaredMethod(
            "sampleAndLerp", int.class, int.class, int.class,
            double.class, double.class, double.class, double.class
        );
        vanillaSample.setAccessible(true);

        Random rng = new Random(987654321L);
        for (int i = 0; i < 50_000; i++) {
            int gx = rng.nextInt(10_000) - 5_000;
            int gy = rng.nextInt(10_000) - 5_000;
            int gz = rng.nextInt(10_000) - 5_000;
            double dx = rng.nextDouble();
            double sdy = rng.nextDouble();
            double dz = rng.nextDouble();
            double dy = rng.nextDouble();

            double expected = (double) vanillaSample.invoke(noise, gx, gy, gz, dx, sdy, dz, dy);
            double actual = FastPerlinMath.sampleAndLerp(unpacked, gx, gy, gz, dx, sdy, dz, dy);
            assertEquals(expected, actual, 0.0, "Perlin mismatch at iteration " + i);
        }
    }
    //?}
}
