package com.ludicrous.mixin.server.io.chunk;

import com.ludicrous.server.io.BoundedIoExecutorFactory;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadFactory;

/**
 * Replaces vanilla's unbounded {@code Executors.newCachedThreadPool} in {@link Util#makeIoExecutor}
 * with Ludicrous's hardware-governed bounded {@link BoundedIoExecutorFactory} so Singleplayer and
 * Dedicated Server chunk/region I/O never spawns runaway threads on laptops or saturates CPUs.
 * Auto-yields if C2ME is installed.
 */
@Mixin(Util.class)
public final class BoundedIoPoolMixin {
    @Redirect(
        method = "makeIoExecutor",
        at = @At(
            value = "INVOKE",
            target = "Ljava/util/concurrent/Executors;newCachedThreadPool(Ljava/util/concurrent/ThreadFactory;)Ljava/util/concurrent/ExecutorService;"
        )
    )
    private static ExecutorService ludicrous$createBoundedIoPool(ThreadFactory threadFactory) {
        return BoundedIoExecutorFactory.createBoundedIoPool(threadFactory);
    }
}
