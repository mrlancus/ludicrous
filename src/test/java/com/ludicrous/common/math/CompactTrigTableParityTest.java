package com.ludicrous.common.math;

import net.minecraft.util.Mth;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that {@link CompactTrigTable} matches Minecraft 26.2's {@link Mth#sin(double)} and
 * {@link Mth#cos(double)} across all 65,536 quantized steps while using 4x less memory (64 KB).
 */
class CompactTrigTableParityTest {
    @Test
    void matchesVanillaMthSinAndCosAcrossAllQuantizedStepsAndRandomInputs() {
        assertTrue(CompactTrigTable.tableBytes() <= 66_000, "Quarter-wave table should be ~64 KB");

        // Verify all 65,536 discrete angles
        for (int i = 0; i < 65536; i++) {
            double rad = (i * Math.PI * 2.0) / 65536.0;
            float expectedSin = (float) Math.sin(rad);
            float actualSin = CompactTrigTable.sinByIndex(i);
            assertEquals(expectedSin, actualSin, 1.0e-6f, "Sin mismatch at index " + i);
        }

        // Verify 10,000 random double angles against vanilla Mth.sin / Mth.cos directly
        Random rng = new Random(0xC0515E12L);
        for (int i = 0; i < 10_000; i++) {
            double rad = (rng.nextDouble() - 0.5) * 1000.0;
            assertEquals(Mth.sin(rad), CompactTrigTable.sin(rad), 1.0e-6f, "Mth.sin mismatch for " + rad);
            assertEquals(Mth.cos(rad), CompactTrigTable.cos(rad), 1.0e-6f, "Mth.cos mismatch for " + rad);
        }
    }
}
