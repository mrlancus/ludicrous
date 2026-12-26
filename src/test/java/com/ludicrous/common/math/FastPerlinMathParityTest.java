package com.ludicrous.common.math;

import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.synth.ImprovedNoise;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies bit-for-bit IEEE-754 parity of {@link FastPerlinMath} against vanilla
 * {@link SimplexNoise} and {@link ImprovedNoise} across 100,000 random samples.
 */
class FastPerlinMathParityTest {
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
}
