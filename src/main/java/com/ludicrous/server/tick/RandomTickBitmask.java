package com.ludicrous.server.tick;

import java.util.Arrays;

/**
 * Compact 4096-bit (512-byte) bitmask tracking which block positions inside a 16x16x16
 * {@code LevelChunkSection} contain a randomly ticking block or fluid.
 *
 * <p>Allows {@code ServerLevel#tickChunk} to skip {@code PalettedContainer} decoding in O(1)
 * whenever the randomly selected coordinate is not randomly ticking—preserving the exact vanilla
 * RNG call sequence and probabilities.
 */
public final class RandomTickBitmask {
    private static final int LONGS = 4096 / Long.SIZE; // 64 longs = 512 bytes
    private final long[] bits = new long[LONGS];
    private int tickingCount;

    public static int index(int x, int y, int z) {
        return ((y & 15) << 8) | ((z & 15) << 4) | (x & 15);
    }

    public boolean get(int x, int y, int z) {
        int idx = index(x, y, z);
        return ((bits[idx >>> 6] >>> (idx & 63)) & 1L) != 0L;
    }

    public void set(int x, int y, int z, boolean ticking) {
        int idx = index(x, y, z);
        int word = idx >>> 6;
        long mask = 1L << (idx & 63);
        boolean wasSet = (bits[word] & mask) != 0L;
        if (ticking && !wasSet) {
            bits[word] |= mask;
            tickingCount++;
        } else if (!ticking && wasSet) {
            bits[word] &= ~mask;
            tickingCount--;
        }
    }

    public void clear() {
        Arrays.fill(bits, 0L);
        tickingCount = 0;
    }

    public int tickingCount() {
        return tickingCount;
    }

    public boolean isEmpty() {
        return tickingCount == 0;
    }
}
