package com.ludicrous.mixin.common.network.varint;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.network.FastVarIntMath;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accelerates {@link VarInt#getByteSize(int)} and {@link VarInt#write(ByteBuf, int)} with O(1)
 * branchless byte-length lookup and batched Netty writes. 100% wire-format identical and
 * Hypixel Watchdog safe. Auto-yields if Krypton is installed.
 */
@Mixin(VarInt.class)
public final class FastVarIntMixin {
    @Inject(method = "getByteSize", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$fastVarIntByteSize(int value, CallbackInfoReturnable<Integer> cir) {
        if (LudicrousBootstrap.isMasterEnabled() && LudicrousBootstrap.config().server.fastNetworkVarInt) {
            cir.setReturnValue(FastVarIntMath.getByteSize(value));
        }
    }

    @Inject(method = "write", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$fastVarIntWrite(ByteBuf buf, int value, CallbackInfoReturnable<ByteBuf> cir) {
        if (LudicrousBootstrap.isMasterEnabled() && LudicrousBootstrap.config().server.fastNetworkVarInt) {
            cir.setReturnValue(FastVarIntMath.write(buf, value));
        }
    }
}
