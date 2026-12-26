package com.ludicrous.common.network;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.network.VarInt;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies exact byte-for-byte wire parity of {@link FastVarIntMath} against vanilla {@link VarInt}
 * across all 32-bit edge values and 100,000 random integers.
 */
class FastVarIntMathParityTest {
    @Test
    void matchesVanillaVarIntByteSizeAndWireBytesAcrossAllEdgeValuesAndRandomSamples() {
        int[] edgeValues = {
            0, 1, 2, 63, 64, 127, 128, 129,
            16383, 16384, 16385,
            2097151, 2097152, 2097153,
            268435455, 268435456, 268435457,
            Integer.MAX_VALUE - 1, Integer.MAX_VALUE,
            -1, -2, -127, -128, -16384, Integer.MIN_VALUE + 1, Integer.MIN_VALUE
        };

        ByteBuf vanillaBuf = Unpooled.buffer(16);
        ByteBuf fastBuf = Unpooled.buffer(16);
        try {
            for (int value : edgeValues) {
                verifyValue(value, vanillaBuf, fastBuf);
            }
            Random rng = new Random(0x51A7E123L);
            for (int i = 0; i < 100_000; i++) {
                verifyValue(rng.nextInt(), vanillaBuf, fastBuf);
            }
        } finally {
            vanillaBuf.release();
            fastBuf.release();
        }
    }

    private static void verifyValue(int value, ByteBuf vanillaBuf, ByteBuf fastBuf) {
        int expectedSize = VarInt.getByteSize(value);
        int actualSize = FastVarIntMath.getByteSize(value);
        assertEquals(expectedSize, actualSize, "getByteSize mismatch for " + value);

        vanillaBuf.clear();
        fastBuf.clear();
        VarInt.write(vanillaBuf, value);
        FastVarIntMath.write(fastBuf, value);

        assertEquals(expectedSize, fastBuf.readableBytes(), "written length mismatch for " + value);
        assertEquals(vanillaBuf.readableBytes(), fastBuf.readableBytes(), "byte count mismatch for " + value);
        while (vanillaBuf.isReadable()) {
            assertEquals(vanillaBuf.readByte(), fastBuf.readByte(), "wire byte mismatch for " + value);
        }

        // Verify vanilla VarInt.read decodes back to the exact original integer
        fastBuf.readerIndex(0);
        assertEquals(value, VarInt.read(fastBuf), "round-trip decode mismatch for " + value);
    }
}
