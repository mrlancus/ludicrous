package com.ludicrous.common.math;

/**
 * Bit-for-bit vanilla-identical Voronoi biome selector for {@code BiomeManager#getBiome(BlockPos)}.
 *
 * <p>Eliminates 24 {@code Math.floorMod(long, 1024)} calls (replaced by exact bitmask {@code & 1023L}),
 * replaces divisions by {@code 4.0} and {@code 1024.0} with exact power-of-two multiplications,
 * shares partial LCG prefixes across the 8 Voronoi corners (saving 10 LCG steps per lookup),
 * and unrolls the 8-corner search in exact vanilla index order (0..7) and IEEE-754 summation order.</p>
 */
public final class FastBiomeLookupMath {
    private static final long LCG_MULT = 6364136223846793005L;
    private static final long LCG_INC = 1442695040888963407L;
    private static final double INV_1024 = 1.0 / 1024.0;

    private FastBiomeLookupMath() {
    }

    /**
     * Returns the winning Voronoi corner index in {@code [0, 7]} where bit 2 = +X, bit 1 = +Y, bit 0 = +Z,
     * bit-for-bit identical to vanilla {@code BiomeManager#getBiome(BlockPos)}.
     */
    public static int selectCornerIndex(long seed, int blockX, int blockY, int blockZ) {
        int ix = blockX - 2;
        int iy = blockY - 2;
        int iz = blockZ - 2;

        int qx0 = ix >> 2;
        int qy0 = iy >> 2;
        int qz0 = iz >> 2;
        int qx1 = qx0 + 1;
        int qy1 = qy0 + 1;
        int qz1 = qz0 + 1;

        double dx0 = (ix & 3) * 0.25;
        double dy0 = (iy & 3) * 0.25;
        double dz0 = (iz & 3) * 0.25;
        double dx1 = dx0 - 1.0;
        double dy1 = dy0 - 1.0;
        double dz1 = dz0 - 1.0;

        long sx0 = lcg(seed, qx0);
        long sxy00 = lcg(sx0, qy0);
        long sxy01 = lcg(sx0, qy1);

        int bestIdx = 0;
        double bestDist = cornerDist(sxy00, seed, qx0, qy0, qz0, dx0, dy0, dz0);

        double d = cornerDist(sxy00, seed, qx0, qy0, qz1, dx0, dy0, dz1);
        if (d < bestDist) { bestDist = d; bestIdx = 1; }

        d = cornerDist(sxy01, seed, qx0, qy1, qz0, dx0, dy1, dz0);
        if (d < bestDist) { bestDist = d; bestIdx = 2; }

        d = cornerDist(sxy01, seed, qx0, qy1, qz1, dx0, dy1, dz1);
        if (d < bestDist) { bestDist = d; bestIdx = 3; }

        long sx1 = lcg(seed, qx1);
        long sxy10 = lcg(sx1, qy0);
        long sxy11 = lcg(sx1, qy1);

        d = cornerDist(sxy10, seed, qx1, qy0, qz0, dx1, dy0, dz0);
        if (d < bestDist) { bestDist = d; bestIdx = 4; }

        d = cornerDist(sxy10, seed, qx1, qy0, qz1, dx1, dy0, dz1);
        if (d < bestDist) { bestDist = d; bestIdx = 5; }

        d = cornerDist(sxy11, seed, qx1, qy1, qz0, dx1, dy1, dz0);
        if (d < bestDist) { bestDist = d; bestIdx = 6; }

        d = cornerDist(sxy11, seed, qx1, qy1, qz1, dx1, dy1, dz1);
        if (d < bestDist) { bestIdx = 7; }

        return bestIdx;
    }

    private static double cornerDist(
        long sxy,
        long seed,
        int qx,
        int qy,
        int qz,
        double dx,
        double dy,
        double dz
    ) {
        long s = lcg(sxy, qz);
        s = lcg(s, qx);
        s = lcg(s, qy);
        s = lcg(s, qz);

        double fx = fiddle(s);
        s = lcg(s, seed);
        double fy = fiddle(s);
        s = lcg(s, seed);
        double fz = fiddle(s);

        double zSum = dz + fz;
        double ySum = dy + fy;
        double xSum = dx + fx;
        // Preserve exact vanilla evaluation order: square(dz+fz) + square(dy+fy) + square(dx+fx)
        return (zSum * zSum + ySum * ySum) + xSum * xSum;
    }

    private static long lcg(long state, long salt) {
        state *= state * LCG_MULT + LCG_INC;
        return state + salt;
    }

    private static double fiddle(long state) {
        double normalized = ((int) ((state >> 24) & 1023L)) * INV_1024;
        return (normalized - 0.5) * 0.9;
    }
}
