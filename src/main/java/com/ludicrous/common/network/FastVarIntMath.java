package com.ludicrous.common.network;

import io.netty.buffer.ByteBuf;

/**
 * Branchless O(1) VarInt byte-length lookup and batched multi-byte Netty VarInt writer
 * (100% wire-format identical to vanilla {@code VarInt}, zero packet order or protocol changes).
 */
public final class FastVarIntMath {
    /**
     * Maps {@code Integer.numberOfLeadingZeros(value)} (0..32) to exact Minecraft VarInt byte length (1..5).
     */
    private static final int[] EXACT_BYTE_LENGTHS = new int[33];

    static {
        for (int i = 0; i <= 32; i++) {
            EXACT_BYTE_LENGTHS[i] = (int) Math.ceil((31.0 - (i - 1)) / 7.0);
        }
        EXACT_BYTE_LENGTHS[32] = 1; // value == 0 -> 1 byte
    }

    private FastVarIntMath() {
    }

    /**
     * Exact O(1) equivalent of {@code VarInt.getByteSize(int)}.
     */
    public static int getByteSize(int value) {
        return EXACT_BYTE_LENGTHS[Integer.numberOfLeadingZeros(value)];
    }

    /**
     * Exact batched equivalent of {@code VarInt.write(ByteBuf, int)}, performing a single Netty
     * buffer write for 1–4 byte VarInts (covering >99.9% of Minecraft protocol VarInts).
     */
    public static ByteBuf write(ByteBuf buf, int value) {
        if ((value & (0xFFFFFFFF << 7)) == 0) {
            buf.writeByte(value);
        } else if ((value & (0xFFFFFFFF << 14)) == 0) {
            int w = (value & 0x7F | 0x80) << 8 | (value >>> 7);
            buf.writeShort(w);
        } else if ((value & (0xFFFFFFFF << 21)) == 0) {
            int w = (value & 0x7F | 0x80) << 16
                | ((value >>> 7) & 0x7F | 0x80) << 8
                | (value >>> 14);
            buf.writeMedium(w);
        } else if ((value & (0xFFFFFFFF << 28)) == 0) {
            int w = (value & 0x7F | 0x80) << 24
                | ((value >>> 7) & 0x7F | 0x80) << 16
                | ((value >>> 14) & 0x7F | 0x80) << 8
                | (value >>> 21);
            buf.writeInt(w);
        } else {
            int w = (value & 0x7F | 0x80) << 24
                | ((value >>> 7) & 0x7F | 0x80) << 16
                | ((value >>> 14) & 0x7F | 0x80) << 8
                | ((value >>> 21) & 0x7F | 0x80);
            buf.writeInt(w);
            buf.writeByte(value >>> 28);
        }
        return buf;
    }
}
