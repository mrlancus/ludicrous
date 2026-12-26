package com.ludicrous.common.math;

/**
 * Compact quarter-wave sine/cosine lookup table matching Minecraft 26.2's 65,536-step {@code Mth}
 * quantization while using 4x less memory (64 KB vs. 256 KB) for better L1/L2 CPU cache residency.
 */
public final class CompactTrigTable {
    private static final int TABLE_BITS = 16;
    private static final int FULL_SIZE = 1 << TABLE_BITS;          // 65536
    private static final int HALF_SIZE = FULL_SIZE >> 1;           // 32768
    private static final int QUARTER_SIZE = FULL_SIZE >> 2;        // 16384
    private static final int FULL_MASK = FULL_SIZE - 1;            // 65535
    private static final double RAD_TO_INDEX = FULL_SIZE / (Math.PI * 2.0); // 10430.378350470453

    private static final float[] QUARTER_SIN = new float[QUARTER_SIZE + 1];

    static {
        for (int i = 0; i <= QUARTER_SIZE; i++) {
            QUARTER_SIN[i] = (float) Math.sin(i * Math.PI * 2.0 / FULL_SIZE);
        }
    }

    private CompactTrigTable() {
    }

    public static float sin(double radians) {
        int index = (int) ((long) (radians * RAD_TO_INDEX) & FULL_MASK);
        return sinByIndex(index);
    }

    public static float cos(double radians) {
        int index = (int) ((long) (radians * RAD_TO_INDEX + QUARTER_SIZE) & FULL_MASK);
        return sinByIndex(index);
    }

    public static float sinByIndex(int index) {
        int masked = index & FULL_MASK;
        int halfIndex = masked & (HALF_SIZE - 1);
        int qIndex = halfIndex <= QUARTER_SIZE ? halfIndex : (HALF_SIZE - halfIndex);
        float value = QUARTER_SIN[qIndex];
        return (masked & HALF_SIZE) == 0 ? value : -value;
    }

    public static int tableBytes() {
        return QUARTER_SIN.length * Float.BYTES;
    }
}
