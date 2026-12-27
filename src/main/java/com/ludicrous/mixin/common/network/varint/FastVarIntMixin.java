package com.ludicrous.mixin.common.network.varint;

import com.ludicrous.common.network.FastVarIntMath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * Accelerates {@link VarInt#getByteSize(int)} and {@link VarInt#write(ByteBuf, int)} with O(1)
 * branchless byte-length lookup and batched Netty writes using {@code @Overwrite} (zero
 * {@code CallbackInfoReturnable}, zero {@code Integer} boxing, zero volatile reads even on 1-byte
 * VarInts). Startup-gated via {@code FAST_NETWORK_VARINT} and auto-yields to Krypton.
 */
@Mixin(VarInt.class)
public final class FastVarIntMixin {
    /**
     * @author Ludicrous
     * @reason O(1) leading-zero table lookup without CallbackInfoReturnable/Integer boxing overhead.
     */
    @Overwrite
    public static int getByteSize(int value) {
        return FastVarIntMath.getByteSize(value);
    }

    /**
     * @author Ludicrous
     * @reason Batched big-endian VarInt Netty writes without CallbackInfoReturnable overhead.
     */
    @Overwrite
    public static ByteBuf write(ByteBuf buf, int value) {
        return FastVarIntMath.write(buf, value);
    }
}
