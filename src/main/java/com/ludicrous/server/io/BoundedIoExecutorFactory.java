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
        int base = Math.max(1, configuredServerIoThreads);
        // Allow 2x headroom so concurrent read/write/download pools never starve or deadlock,
        // while staying strictly bounded (2..16 instead of unbounded).
        return Math.min(16, Math.max(2, base * 2));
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
