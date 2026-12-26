package com.ludicrous.client.culling;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Low-priority background occlusion culling coordinator for entities, block entities, and particles.
 *
 * <p>The render thread NEVER blocks on raytracing—it performs O(1) cache lookups and queues stale
 * targets for a single daemon worker thread. Any uncached or expired target defaults conservatively
 * to VISIBLE so entities never pop out erroneously.
 */
public final class AsyncOcclusionManager {
    private static final long RESULT_TTL_MS = 120L;
    private static final int MAX_PENDING_TASKS = 4096;
    private static final int MAX_CACHE_ENTRIES = 8192;

    private record OcclusionTask(
        boolean isEntity,
        int entityId,
        long blockPosKey,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
    }

    private static final ConcurrentHashMap<Integer, Long> ENTITY_CACHE = new ConcurrentHashMap<>(512);
    private static final ConcurrentHashMap<Long, Long> BLOCK_ENTITY_CACHE = new ConcurrentHashMap<>(512);
    private static final ConcurrentHashMap<Long, Long> POINT_CACHE = new ConcurrentHashMap<>(512);
    private static final ConcurrentLinkedQueue<OcclusionTask> QUEUE = new ConcurrentLinkedQueue<>();
    private static final AtomicBoolean WORKER_STARTED = new AtomicBoolean(false);

    private static volatile ClientLevel activeLevel;
    private static volatile double lastCamX;
    private static volatile double lastCamY;
    private static volatile double lastCamZ;
    private static volatile int queueSizeApprox;

    private AsyncOcclusionManager() {
    }

    public static void ensureWorkerStarted() {
        if (WORKER_STARTED.compareAndSet(false, true)) {
            Thread worker = new Thread(AsyncOcclusionManager::workerLoop, "Ludicrous-Occlusion");
            worker.setDaemon(true);
            worker.setPriority(Thread.MIN_PRIORITY + 1);
            worker.start();
        }
    }

    public static void clearCaches() {
        ENTITY_CACHE.clear();
        BLOCK_ENTITY_CACHE.clear();
        POINT_CACHE.clear();
        QUEUE.clear();
        queueSizeApprox = 0;
    }

    private static void syncWorldAndCamera(ClientLevel level, double camX, double camY, double camZ) {
        if (level != activeLevel) {
            activeLevel = level;
            clearCaches();
        }
        // Invalidate caches quickly on large camera teleports / snaps (> 4 blocks)
        double ddx = camX - lastCamX;
        double ddy = camY - lastCamY;
        double ddz = camZ - lastCamZ;
        if (ddx * ddx + ddy * ddy + ddz * ddz > 16.0) {
            ENTITY_CACHE.clear();
            BLOCK_ENTITY_CACHE.clear();
            POINT_CACHE.clear();
        }
        lastCamX = camX;
        lastCamY = camY;
        lastCamZ = camZ;
    }

    public static boolean isEntityOccluded(Entity entity, double camX, double camY, double camZ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.culling.asyncOcclusionCulling) {
            return false;
        }
        if (entity == null || isExemptEntity(entity, cfg)) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return false;
        }
        if (entity == mc.player || entity == mc.getCameraEntity() || entity.isPassengerOfSameVehicle(mc.player)) {
            return false;
        }

        // Fast close safety radius check directly on render thread (zero allocation)
        double safeR = cfg.culling.closeSafetyRadius;
        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq <= safeR * safeR) {
            return false;
        }
        double maxDist = cfg.culling.occlusionTraceDistance;
        if (distSq > maxDist * maxDist) {
            return false;
        }

        ensureWorkerStarted();
        syncWorldAndCamera(mc.level, camX, camY, camZ);

        long now = System.currentTimeMillis();
        int id = entity.getId();
        Long packed = ENTITY_CACHE.get(id);
        if (packed != null) {
            long ts = unpackTimestamp(packed);
            boolean occluded = unpackOccluded(packed);
            if (now - ts <= RESULT_TTL_MS) {
                return occluded;
            }
            // Refresh stale entry asynchronously while returning conservative last value only if recent
            enqueueEntity(entity);
            return occluded && (now - ts <= RESULT_TTL_MS * 2L);
        }

        enqueueEntity(entity);
        return false; // Always default to visible until worker confirms occlusion
    }

    public static boolean isBlockEntityOccluded(BlockEntity blockEntity, Vec3 cameraPos) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.culling.cullBlockEntities || cameraPos == null || blockEntity == null) {
            return false;
        }
        if (isExemptBlockEntity(blockEntity)) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return false;
        }

        BlockPos pos = blockEntity.getBlockPos();
        double safeR = cfg.culling.closeSafetyRadius;
        double dx = (pos.getX() + 0.5) - cameraPos.x;
        double dy = (pos.getY() + 0.5) - cameraPos.y;
        double dz = (pos.getZ() + 0.5) - cameraPos.z;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq <= safeR * safeR) {
            return false;
        }
        double maxDist = cfg.culling.occlusionTraceDistance;
        if (distSq > maxDist * maxDist) {
            return false;
        }

        ensureWorkerStarted();
        syncWorldAndCamera(mc.level, cameraPos.x, cameraPos.y, cameraPos.z);

        long now = System.currentTimeMillis();
        long key = pos.asLong();
        Long packed = BLOCK_ENTITY_CACHE.get(key);
        if (packed != null) {
            long ts = unpackTimestamp(packed);
            boolean occluded = unpackOccluded(packed);
            if (now - ts <= RESULT_TTL_MS) {
                return occluded;
            }
            enqueueBlockEntity(pos, key);
            return occluded && (now - ts <= RESULT_TTL_MS * 2L);
        }

        enqueueBlockEntity(pos, key);
        return false;
    }

    /**
     * Lightweight cached point-occlusion check for particles behind solid walls.
     * Quantizes particle position to integer voxel coordinates and caches results briefly to keep
     * per-particle overhead near zero even in heavy particle storms.
     */
    public static boolean isParticleOccluded(double x, double y, double z, double camX, double camY, double camZ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.culling.cullParticles) {
            return false;
        }

        double safeR = Math.max(4.0, cfg.culling.closeSafetyRadius);
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;
        if (distSq <= safeR * safeR) {
            return false;
        }
        double maxDist = cfg.culling.occlusionTraceDistance;
        if (distSq > maxDist * maxDist) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc != null ? mc.level : null;
        if (level == null) {
            return false;
        }
        syncWorldAndCamera(level, camX, camY, camZ);

        int bx = (int) Math.floor(x);
        int by = (int) Math.floor(y);
        int bz = (int) Math.floor(z);
        long key = BlockPos.asLong(bx, by, bz);

        long now = System.currentTimeMillis();
        Long packed = POINT_CACHE.get(key);
        if (packed != null && (now - unpackTimestamp(packed)) <= 100L) {
            return unpackOccluded(packed);
        }

        int maxSteps = Math.min(256, (int) Math.ceil(Math.sqrt(distSq) * 1.5) + 2);
        boolean occluded = VoxelDdaRaytracer.isPointOccluded(
            camX, camY, camZ,
            bx + 0.5, by + 0.5, bz + 0.5,
            maxSteps,
            (sx, sy, sz) -> isOpaqueFullBlockSafe(level, sx, sy, sz)
        );
        if (POINT_CACHE.size() > MAX_CACHE_ENTRIES) {
            POINT_CACHE.clear();
        }
        POINT_CACHE.put(key, packResult(now, occluded));
        return occluded;
    }

    private static boolean isExemptEntity(Entity entity, LudicrousConfig cfg) {
        if (cfg.culling.exemptGlowingEntities && entity.isCurrentlyGlowing()) {
            return true;
        }
        if (entity instanceof EnderDragon || entity instanceof WitherBoss) {
            return true;
        }
        if (cfg.hypixel.skyblockModSafetyExemptions && entity.hasCustomName() && entity.isInvisible()) {
            // Never accidentally hide floating Skyblock quest/boss/dungeon marker holograms within medium range
            double dx = entity.getX() - lastCamX;
            double dy = entity.getY() - lastCamY;
            double dz = entity.getZ() - lastCamZ;
            if (dx * dx + dy * dy + dz * dz < 256.0) { // within 16 blocks
                return true;
            }
        }
        return false;
    }

    private static boolean isExemptBlockEntity(BlockEntity blockEntity) {
        return blockEntity instanceof BeaconBlockEntity
            || blockEntity instanceof TheEndGatewayBlockEntity
            || blockEntity instanceof StructureBlockEntity;
    }

    private static void enqueueEntity(Entity entity) {
        if (queueSizeApprox >= MAX_PENDING_TASKS) {
            return;
        }
        AABB box = entity.getBoundingBox();
        QUEUE.offer(new OcclusionTask(
            true,
            entity.getId(),
            0L,
            box.minX, box.minY, box.minZ,
            box.maxX, box.maxY, box.maxZ
        ));
        queueSizeApprox++;
    }

    private static void enqueueBlockEntity(BlockPos pos, long key) {
        if (queueSizeApprox >= MAX_PENDING_TASKS) {
            return;
        }
        QUEUE.offer(new OcclusionTask(
            false,
            0,
            key,
            pos.getX(), pos.getY(), pos.getZ(),
            pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0
        ));
        queueSizeApprox++;
    }

    private static void workerLoop() {
        while (true) {
            try {
                OcclusionTask task = QUEUE.poll();
                if (task == null) {
                    queueSizeApprox = 0;
                    Thread.sleep(4L);
                    continue;
                }
                if (queueSizeApprox > 0) {
                    queueSizeApprox--;
                }

                ClientLevel level = activeLevel;
                if (level == null) {
                    continue;
                }

                LudicrousConfig cfg = LudicrousBootstrap.config();
                double camX = lastCamX;
                double camY = lastCamY;
                double camZ = lastCamZ;

                boolean occluded = VoxelDdaRaytracer.isBoxOccluded(
                    camX, camY, camZ,
                    task.minX, task.minY, task.minZ,
                    task.maxX, task.maxY, task.maxZ,
                    cfg.culling.closeSafetyRadius,
                    cfg.culling.occlusionTraceDistance,
                    (bx, by, bz) -> isOpaqueFullBlockSafe(level, bx, by, bz)
                );

                long now = System.currentTimeMillis();
                long packed = packResult(now, occluded);
                if (task.isEntity) {
                    if (ENTITY_CACHE.size() > MAX_CACHE_ENTRIES) {
                        ENTITY_CACHE.clear();
                    }
                    ENTITY_CACHE.put(task.entityId, packed);
                } else {
                    if (BLOCK_ENTITY_CACHE.size() > MAX_CACHE_ENTRIES) {
                        BLOCK_ENTITY_CACHE.clear();
                    }
                    BLOCK_ENTITY_CACHE.put(task.blockPosKey, packed);
                }
            } catch (Throwable ignored) {
                // Never crash the occlusion background thread on concurrent chunk unload/reload
            }
        }
    }

    /**
     * Lock-free, non-blocking chunk opacity lookup safe from the background worker thread.
     * Conservatively returns {@code false} for out-of-bounds, unloaded chunks, or non-solid blocks.
     */
    private static boolean isOpaqueFullBlockSafe(ClientLevel level, int bx, int by, int bz) {
        if (by < level.getMinY() || by > level.getMaxY()) {
            return false;
        }
        LevelChunk chunk = level.getChunkSource().getChunkNow(bx >> 4, bz >> 4);
        if (chunk == null) {
            return false;
        }
        int sectionIdx = chunk.getSectionIndex(by);
        LevelChunkSection[] sections = chunk.getSections();
        if (sectionIdx < 0 || sectionIdx >= sections.length) {
            return false;
        }
        LevelChunkSection section = sections[sectionIdx];
        if (section == null || section.hasOnlyAir()) {
            return false;
        }
        BlockState state = section.getBlockState(bx & 15, by & 15, bz & 15);
        return state.canOcclude() && state.isSolidRender();
    }

    private static long packResult(long timestampMs, boolean occluded) {
        return (timestampMs << 1) | (occluded ? 1L : 0L);
    }

    private static long unpackTimestamp(long packed) {
        return packed >>> 1;
    }

    private static boolean unpackOccluded(long packed) {
        return (packed & 1L) != 0L;
    }
}
