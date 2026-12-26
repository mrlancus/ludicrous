package com.ludicrous.bootstrap;

import java.util.concurrent.atomic.LongAdder;

/**
 * Lock-free runtime observability counters displayed in the Ludicrous Overview UI,
 * optional compact HUD overlay, and F3 debug line. Zero allocations on hot paths.
 */
public final class LudicrousRuntimeMetrics {
    public enum ThrottleState {
        NORMAL("Focused"),
        UNFOCUSED("Unfocused"),
        MINIMIZED("Minimized");

        private final String label;

        ThrottleState(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    private final LongAdder culledEntities = new LongAdder();
    private final LongAdder culledBlockEntities = new LongAdder();
    private final LongAdder culledParticles = new LongAdder();
    private final LongAdder skippedLightmapUpdates = new LongAdder();
    private final LongAdder performedLightmapUpdates = new LongAdder();
    private final LongAdder skippedIdleDebugDispatches = new LongAdder();
    private final LongAdder cachedHologramDraws = new LongAdder();
    private final LongAdder skippedIdleHopperTicks = new LongAdder();
    private final LongAdder skippedEmptyRandomTickSections = new LongAdder();
    private final LongAdder deduplicatedBlockStateObjects = new LongAdder();
    private final LongAdder batchedTextDraws = new LongAdder();
    private final LongAdder staticBlockEntityFastPaths = new LongAdder();

    private volatile ThrottleState throttleState = ThrottleState.NORMAL;
    private volatile int activeFpsCap = 0;
    private volatile int governedWorkerThreads = 0;

    public record Snapshot(
        long culledEntities,
        long culledBlockEntities,
        long culledParticles,
        long skippedLightmapUpdates,
        long performedLightmapUpdates,
        long skippedIdleDebugDispatches,
        long cachedHologramDraws,
        long skippedIdleHopperTicks,
        long skippedEmptyRandomTickSections,
        long deduplicatedBlockStateObjects,
        long batchedTextDraws,
        long staticBlockEntityFastPaths,
        ThrottleState throttleState,
        int activeFpsCap,
        int governedWorkerThreads
    ) {
        public double lightmapSkipPercent() {
            long total = skippedLightmapUpdates + performedLightmapUpdates;
            if (total == 0L) {
                return 0.0;
            }
            return (skippedLightmapUpdates * 100.0) / total;
        }

        public String f3CompactSummary() {
            return "LM-Skip:%d (%.0f%%) | Dedup:%d | Culled E:%d BE:%d P:%d | Txt:%d".formatted(
                skippedLightmapUpdates,
                lightmapSkipPercent(),
                deduplicatedBlockStateObjects,
                culledEntities,
                culledBlockEntities,
                culledParticles,
                batchedTextDraws + cachedHologramDraws
            );
        }
    }

    public void recordCulledEntity() {
        culledEntities.increment();
    }

    public void recordCulledBlockEntity() {
        culledBlockEntities.increment();
    }

    public void recordCulledParticle() {
        culledParticles.increment();
    }

    public void recordSkippedLightmapUpdate() {
        skippedLightmapUpdates.increment();
    }

    public void recordPerformedLightmapUpdate() {
        performedLightmapUpdates.increment();
    }

    public void recordSkippedIdleDebugDispatch() {
        skippedIdleDebugDispatches.increment();
    }

    public void recordCachedHologramDraw() {
        cachedHologramDraws.increment();
    }

    public void recordSkippedIdleHopperTick() {
        skippedIdleHopperTicks.increment();
    }

    public void recordSkippedEmptyRandomTickSection() {
        skippedEmptyRandomTickSections.increment();
    }

    public void recordDeduplicatedBlockStateObject() {
        deduplicatedBlockStateObjects.increment();
    }

    public void recordBatchedTextDraw() {
        batchedTextDraws.increment();
    }

    public void recordStaticBlockEntityFastPath() {
        staticBlockEntityFastPaths.increment();
    }

    public void updateThrottleState(ThrottleState state, int fpsCap) {
        this.throttleState = state == null ? ThrottleState.NORMAL : state;
        this.activeFpsCap = fpsCap;
    }

    public void recordGovernedWorkerThreads(int threads) {
        this.governedWorkerThreads = threads;
    }

    public Snapshot snapshot() {
        return new Snapshot(
            culledEntities.sum(),
            culledBlockEntities.sum(),
            culledParticles.sum(),
            skippedLightmapUpdates.sum(),
            performedLightmapUpdates.sum(),
            skippedIdleDebugDispatches.sum(),
            cachedHologramDraws.sum(),
            skippedIdleHopperTicks.sum(),
            skippedEmptyRandomTickSections.sum(),
            deduplicatedBlockStateObjects.sum(),
            batchedTextDraws.sum(),
            staticBlockEntityFastPaths.sum(),
            throttleState,
            activeFpsCap,
            governedWorkerThreads
        );
    }

    public void reset() {
        culledEntities.reset();
        culledBlockEntities.reset();
        culledParticles.reset();
        skippedLightmapUpdates.reset();
        performedLightmapUpdates.reset();
        skippedIdleDebugDispatches.reset();
        cachedHologramDraws.reset();
        skippedIdleHopperTicks.reset();
        skippedEmptyRandomTickSections.reset();
        deduplicatedBlockStateObjects.reset();
        batchedTextDraws.reset();
        staticBlockEntityFastPaths.reset();
        throttleState = ThrottleState.NORMAL;
        activeFpsCap = 0;
        governedWorkerThreads = 0;
    }
}
