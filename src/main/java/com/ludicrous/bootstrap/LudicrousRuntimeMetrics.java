package com.ludicrous.bootstrap;

import java.util.concurrent.atomic.LongAdder;

/**
 * Lock-free runtime observability counters displayed in the Ludicrous Overview UI and F3 debug line.
 * Zero allocations on hot paths.
 */
public final class LudicrousRuntimeMetrics {
    private final LongAdder culledEntities = new LongAdder();
    private final LongAdder culledBlockEntities = new LongAdder();
    private final LongAdder culledParticles = new LongAdder();
    private final LongAdder skippedLightmapUpdates = new LongAdder();
    private final LongAdder cachedHologramDraws = new LongAdder();
    private final LongAdder skippedIdleHopperTicks = new LongAdder();
    private final LongAdder skippedEmptyRandomTickSections = new LongAdder();

    public record Snapshot(
        long culledEntities,
        long culledBlockEntities,
        long culledParticles,
        long skippedLightmapUpdates,
        long cachedHologramDraws,
        long skippedIdleHopperTicks,
        long skippedEmptyRandomTickSections
    ) {
        public String f3CompactSummary() {
            return "Culled E:%d BE:%d P:%d | LM-Skip:%d | Holo:%d".formatted(
                culledEntities,
                culledBlockEntities,
                culledParticles,
                skippedLightmapUpdates,
                cachedHologramDraws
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

    public void recordCachedHologramDraw() {
        cachedHologramDraws.increment();
    }

    public void recordSkippedIdleHopperTick() {
        skippedIdleHopperTicks.increment();
    }

    public void recordSkippedEmptyRandomTickSection() {
        skippedEmptyRandomTickSections.increment();
    }

    public Snapshot snapshot() {
        return new Snapshot(
            culledEntities.sum(),
            culledBlockEntities.sum(),
            culledParticles.sum(),
            skippedLightmapUpdates.sum(),
            cachedHologramDraws.sum(),
            skippedIdleHopperTicks.sum(),
            skippedEmptyRandomTickSections.sum()
        );
    }

    public void reset() {
        culledEntities.reset();
        culledBlockEntities.reset();
        culledParticles.reset();
        skippedLightmapUpdates.reset();
        cachedHologramDraws.reset();
        skippedIdleHopperTicks.reset();
        skippedEmptyRandomTickSections.reset();
    }
}
