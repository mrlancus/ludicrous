package com.ludicrous.server.io;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * Creates a hardware-governed bounded {@link ThreadPoolExecutor} for Minecraft's region/chunk I/O
 * pools instead of vanilla's unbounded {@code Executors.newCachedThreadPool}, preventing runaway
 * compression thread spikes on Intel MacBooks and laptops while keeping high throughput on desktops.
 */
public final class BoundedIoExecutorFactory {
    private BoundedIoExecutorFactory() {
    }

    public static int computeMaxIoThreads(int configuredServerIoThreads) {
        // Minimum 4 threads so multi-dimension chunk/POI/entity IOWorkers never starve or deadlock,
        // matching LudicrousBootstrap.effectiveServerIoThreads() directly without silent 2x doubling.
        return Math.min(16, Math.max(4, configuredServerIoThreads));
    }

    public static ExecutorService createBoundedIoPool(ThreadFactory threadFactory) {
        int maxThreads = computeMaxIoThreads(LudicrousBootstrap.effectiveServerIoThreads());
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
            maxThreads,
            maxThreads,
            60L,
            TimeUnit.SECONDS,
            new LinkedBlockingQueue<>(),
            threadFactory
        );
        executor.allowCoreThreadTimeOut(true);
        LudicrousConstants.LOGGER.info(
            "Bounded async chunk/region I/O pool initialized (max {} worker threads).",
            maxThreads
        );
        return executor;
    }
}
