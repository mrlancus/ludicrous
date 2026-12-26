package com.ludicrous.mixin.server.io.chunk;

import com.ludicrous.server.io.BoundedIoExecutorFactory;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Replaces vanilla's unbounded {@code Executors.newCachedThreadPool} in {@link Util#makeIoExecutor}
 * ONLY for disk chunk/region I/O ({@code "IO-Worker-"}), leaving client HTTP skin/resource-pack
 * downloads ({@code "Download-"}) unthrottled so Hypixel player heads and server packs load at
 * full speed (Audit M4). Auto-yields if C2ME is installed.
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
    private static ExecutorService ludicrous$createBoundedIoPool(
        ThreadFactory threadFactory,
        String namePrefix,
        boolean daemon
    ) {
        if (namePrefix != null && namePrefix.startsWith("IO-Worker")) {
            return BoundedIoExecutorFactory.createBoundedIoPool(threadFactory);
        }
        return Executors.newCachedThreadPool(threadFactory);
    }
}
