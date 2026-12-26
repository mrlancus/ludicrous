package com.ludicrous.server.tick;

/**
 * Duck interface on {@code LevelChunkSection} exposing O(1) random-tick bitmask queries.
 */
public interface RandomTickSectionView {
    boolean ludicrous$isRandomTickBitmaskReady();

    boolean ludicrous$mayRandomTickAt(int localX, int localY, int localZ);
}
