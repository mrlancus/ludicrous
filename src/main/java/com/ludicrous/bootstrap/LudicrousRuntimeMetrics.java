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
    private final LongAdder armorStandFastPaths = new LongAdder();
    private final LongAdder skippedIdleHopperTicks = new LongAdder();
    private final LongAdder skippedEmptyRandomTickSections = new LongAdder();
    private final LongAdder deduplicatedBlockStateObjects = new LongAdder();
    private final LongAdder batchedTextDraws = new LongAdder();
    private final LongAdder guiTextCacheHits = new LongAdder();
    private final LongAdder scoreboardCacheHits = new LongAdder();
    private final LongAdder frustumCulledBlockEntities = new LongAdder();
    private final LongAdder staticBlockEntityFastPaths = new LongAdder();
    private final LongAdder lightEngineFastPaths = new LongAdder();
    private final LongAdder biomeSamplesSkipped = new LongAdder();
    private final LongAdder shadowPassCulledEntities = new LongAdder();
    private final LongAdder shadowPassCulledBlockEntities = new LongAdder();
    private final LongAdder reversedZShadowFixes = new LongAdder();
    private final LongAdder photonPatchedShaders = new LongAdder();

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
        long armorStandFastPaths,
        long skippedIdleHopperTicks,
        long skippedEmptyRandomTickSections,
        long deduplicatedBlockStateObjects,
        long batchedTextDraws,
        long guiTextCacheHits,
        long scoreboardCacheHits,
        long frustumCulledBlockEntities,
        long staticBlockEntityFastPaths,
        long lightEngineFastPaths,
        long biomeSamplesSkipped,
        long shadowPassCulledEntities,
        long shadowPassCulledBlockEntities,
        long reversedZShadowFixes,
        long photonPatchedShaders,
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

        public long totalCulledBlockEntities() {
            return culledBlockEntities + frustumCulledBlockEntities;
        }

        public long totalCachedTextDraws() {
            return batchedTextDraws + cachedHologramDraws + guiTextCacheHits;
        }

        public long totalShadowPassCulled() {
            return shadowPassCulledEntities + shadowPassCulledBlockEntities;
        }

        public String f3CompactSummary() {
            String base = "LM:%.0f%% | Cull E:%d BE:%d P:%d | Txt:%d SB:%d | Light:%d".formatted(
                lightmapSkipPercent(),
                culledEntities,
                totalCulledBlockEntities(),
                culledParticles,
                totalCachedTextDraws(),
                scoreboardCacheHits,
                lightEngineFastPaths
            );
            if (shadowPassCulledEntities > 0 || shadowPassCulledBlockEntities > 0 || photonPatchedShaders > 0) {
                return base + " | Iris S:%d/%d Ph:%d".formatted(
                    shadowPassCulledEntities,
                    shadowPassCulledBlockEntities,
                    photonPatchedShaders
                );
            }
            return base;
        }
    }

    public void recordCulledEntity() {
        culledEntities.increment();
    }

    public void recordCulledBlockEntity() {
        culledBlockEntities.increment();
    }

    public void recordFrustumCulledBlockEntity() {
        frustumCulledBlockEntities.increment();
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

    public void recordArmorStandFastPath() {
        armorStandFastPaths.increment();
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

    public void recordGuiTextCacheHit() {
        guiTextCacheHits.increment();
    }

    public void recordScoreboardCacheHit() {
        scoreboardCacheHits.increment();
    }

    public void recordStaticBlockEntityFastPath() {
        staticBlockEntityFastPaths.increment();
    }

    public void recordLightEngineFastPath() {
        lightEngineFastPaths.increment();
    }

    public void recordBiomeSampleSkipped() {
        biomeSamplesSkipped.increment();
    }

    public void recordShadowPassCulledEntity() {
        shadowPassCulledEntities.increment();
    }

    public void recordShadowPassCulledBlockEntity() {
        shadowPassCulledBlockEntities.increment();
    }

    public void recordReversedZShadowFix() {
        reversedZShadowFixes.increment();
    }

    public void recordPhotonPatchedShader() {
        photonPatchedShaders.increment();
    }

    public void updateThrottleState(ThrottleState state, int fpsCap) {
        ThrottleState safe = state == null ? ThrottleState.NORMAL : state;
        if (this.throttleState != safe) {
            this.throttleState = safe;
        }
        if (this.activeFpsCap != fpsCap) {
            this.activeFpsCap = fpsCap;
        }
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
            armorStandFastPaths.sum(),
            skippedIdleHopperTicks.sum(),
            skippedEmptyRandomTickSections.sum(),
            deduplicatedBlockStateObjects.sum(),
            batchedTextDraws.sum(),
            guiTextCacheHits.sum(),
            scoreboardCacheHits.sum(),
            frustumCulledBlockEntities.sum(),
            staticBlockEntityFastPaths.sum(),
            lightEngineFastPaths.sum(),
            biomeSamplesSkipped.sum(),
            shadowPassCulledEntities.sum(),
            shadowPassCulledBlockEntities.sum(),
            reversedZShadowFixes.sum(),
            photonPatchedShaders.sum(),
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
        armorStandFastPaths.reset();
        skippedIdleHopperTicks.reset();
        skippedEmptyRandomTickSections.reset();
        deduplicatedBlockStateObjects.reset();
        batchedTextDraws.reset();
        guiTextCacheHits.reset();
        scoreboardCacheHits.reset();
        frustumCulledBlockEntities.reset();
        staticBlockEntityFastPaths.reset();
        lightEngineFastPaths.reset();
        biomeSamplesSkipped.reset();
        shadowPassCulledEntities.reset();
        shadowPassCulledBlockEntities.reset();
        reversedZShadowFixes.reset();
        photonPatchedShaders.reset();
        throttleState = ThrottleState.NORMAL;
        activeFpsCap = 0;
        governedWorkerThreads = 0;
    }
}
