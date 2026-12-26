package com.ludicrous.mixin.common.math.trig;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.common.math.CompactTrigTable;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Replaces vanilla {@code Mth.SIN} table lookups with Ludicrous's 64 KB quarter-wave
 * {@link CompactTrigTable} when enabled via config and master switch (Audit H8).
 * Auto-yields if Lithium is installed.
 */
@Mixin(Mth.class)
public final class MthCompactTrigMixin {
    @Inject(method = "sin(D)F", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$compactSin(double value, CallbackInfoReturnable<Float> cir) {
        if (LudicrousBootstrap.isMasterEnabled() && LudicrousBootstrap.config().memory.compactTrigLookup) {
            cir.setReturnValue(CompactTrigTable.sin(value));
        }
    }

    @Inject(method = "cos(D)F", at = @At("HEAD"), cancellable = true)
    private static void ludicrous$compactCos(double value, CallbackInfoReturnable<Float> cir) {
        if (LudicrousBootstrap.isMasterEnabled() && LudicrousBootstrap.config().memory.compactTrigLookup) {
            cir.setReturnValue(CompactTrigTable.cos(value));
        }
    }
}
