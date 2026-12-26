package com.ludicrous.server.tick;

/**
 * Duck interface on {@code LevelChunkSection} exposing lazily-built O(1) random-tick bitmask queries.
 */
public interface RandomTickSectionView {
    /**
     * Ensures the bitmask is built lazily on first server random-tick access (zero chunk-load cost).
     */
    boolean ludicrous$ensureRandomTickBitmaskReady();

    boolean ludicrous$isRandomTickBitmaskReady();

    boolean ludicrous$mayRandomTickAt(int localX, int localY, int localZ);
}
