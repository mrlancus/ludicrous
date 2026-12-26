package com.ludicrous.mixin.client.tick.workers;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.tick.WorkerThreadGovernor;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Client-only governor that bounds {@link Util#maxAllowedExecutorThreads()} on Intel Macs and
 * low-core laptops to prevent background worker pools from starving the render thread or spiking thermals.
 */
@Mixin(Util.class)
public final class WorkerThreadGovernorMixin {
    @Unique
    private static volatile boolean ludicrous$loggedCap;

    @Inject(method = "maxAllowedExecutorThreads", at = @At("RETURN"), cancellable = true)
    private static void ludicrous$governWorkerThreadCount(CallbackInfoReturnable<Integer> cir) {
        int vanillaThreads = cir.getReturnValueI();
        int governed = WorkerThreadGovernor.computeCurrentCap(
            vanillaThreads,
            LudicrousBootstrap.hardwareProfile(),
            LudicrousBootstrap.config()
        );
        LudicrousBootstrap.metrics().recordGovernedWorkerThreads(governed);

        if (governed != vanillaThreads) {
            if (!ludicrous$loggedCap) {
                ludicrous$loggedCap = true;
                LudicrousConstants.LOGGER.info(
                    "Worker thread governor capped background executor from {} -> {} thread(s) ({})",
                    vanillaThreads,
                    governed,
                    LudicrousBootstrap.hardwareProfile().platformLabel()
                );
            }
            cir.setReturnValue(governed);
        }
    }
}
