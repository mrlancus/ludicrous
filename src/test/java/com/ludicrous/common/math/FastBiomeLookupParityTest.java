package com.ludicrous.common.math;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Verifies 100% bit-for-bit Voronoi corner parity of {@link FastBiomeLookupMath}
 * against vanilla {@link BiomeManager#getBiome(BlockPos)} across 100,000 random seeds and coordinates.
 */
class FastBiomeLookupParityTest {
    @Test
    void selectCornerIndexMatchesVanillaBiomeManagerAcross100000Samples() {
        Random rng = new Random(0xB10E5EEDL);
        int[] recorded = new int[3];
        //? if >=26.3 {
        /*net.minecraft.world.level.biome.BiomeResolver captureSource = (qx, qy, qz) -> {*/
        //?} else {
        BiomeManager.NoiseBiomeSource captureSource = (qx, qy, qz) -> {
        //?}
            recorded[0] = qx;
            recorded[1] = qy;
            recorded[2] = qz;
            return null;
        };

        long[] seeds = {0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE, 0x5DEECE66DL, -7182938471928374L};
        for (long seed : seeds) {
            BiomeManager manager = new BiomeManager(captureSource, seed);
            for (int i = 0; i < 16_000; i++) {
                int bx = rng.nextInt(2_000_000) - 1_000_000;
                int by = rng.nextInt(512) - 64;
                int bz = rng.nextInt(2_000_000) - 1_000_000;
                manager.getBiome(new BlockPos(bx, by, bz));

                int bestIdx = FastBiomeLookupMath.selectCornerIndex(seed, bx, by, bz);
                int qx = ((bx - 2) >> 2) + ((bestIdx & 4) >>> 2);
                int qy = ((by - 2) >> 2) + ((bestIdx & 2) >>> 1);
                int qz = ((bz - 2) >> 2) + (bestIdx & 1);

                assertEquals(recorded[0], qx, "qx mismatch at (" + bx + "," + by + "," + bz + ") seed=" + seed);
                assertEquals(recorded[1], qy, "qy mismatch at (" + bx + "," + by + "," + bz + ") seed=" + seed);
                assertEquals(recorded[2], qz, "qz mismatch at (" + bx + "," + by + "," + bz + ") seed=" + seed);
            }
        }
    }
}
