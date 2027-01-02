package com.ludicrous.client.culling;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.lang.ref.WeakReference;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Zero-boxing, zero-render-thread-raytrace async occlusion culling coordinator for entities,
 * block entities, and particles (Audit H1, H2, H3, M1, M2, M9).
 *
 * <p>Architecture:
 * <ul>
 *   <li>All lookup caches ({@link Int2LongOpenHashMap} / {@link Long2LongOpenHashMap}) and in-flight
 *       deduplication sets are owned exclusively by the render thread — zero locks, zero boxing, zero
 *       {@code System.currentTimeMillis()} inside per-entity loops.</li>
 *   <li>The camera snapshot and timestamp are refreshed ONCE per frame in {@link #beginFrame}.</li>
 *   <li>A single low-priority daemon thread ({@code Ludicrous-Occlusion}) performs all 3D DDA raytraces
 *       (including particles!) and publishes completed results into a lock-free queue drained at the start
 *       of the next frame, tagged with a monotonic {@code generation} so teleports and world switches
 *       never pollute fresh caches with stale results.</li>
 *   <li>Holds only a {@link WeakReference} to {@link ClientLevel} so disconnected worlds are immediately
 *       eligible for GC (Audit H2).</li>
 * </ul>
 */
public final class AsyncOcclusionManager {
    private static final long RESULT_TTL_MS = 120L;
    private static final long PARTICLE_TTL_MS = 100L;
    private static final int MAX_PENDING_TASKS = 4096;
    private static final int MAX_CACHE_ENTRIES = 8192;
    private static final long MISSING = Long.MIN_VALUE;

    private static final byte KIND_ENTITY = 0;
    private static final byte KIND_BLOCK_ENTITY = 1;
    private static final byte KIND_POINT = 2;

    private record CameraSnapshot(
        WeakReference<ClientLevel> levelRef,
        int levelIdentityHash,
        double camX,
        double camY,
        double camZ,
        long generation
    ) {
        static final CameraSnapshot EMPTY = new CameraSnapshot(new WeakReference<>(null), 0, 0.0, 0.0, 0.0, 0L);
    }

    private record OcclusionTask(
        byte kind,
        int entityId,
        long posKey,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ,
        long generation
    ) {
    }

    private record OcclusionResult(
        byte kind,
        int entityId,
        long posKey,
        long packed,
        long generation
    ) {
    }

    // Render-thread-only primitive maps & deduplication sets (zero boxing, zero lock contention!)
    private static final Int2LongOpenHashMap ENTITY_CACHE = new Int2LongOpenHashMap(512);
    private static final Long2LongOpenHashMap BLOCK_ENTITY_CACHE = new Long2LongOpenHashMap(512);
    private static final Long2LongOpenHashMap POINT_CACHE = new Long2LongOpenHashMap(512);
    private static final IntOpenHashSet IN_FLIGHT_ENTITIES = new IntOpenHashSet(256);
    private static final LongOpenHashSet IN_FLIGHT_BLOCK_ENTITIES = new LongOpenHashSet(256);
    private static final LongOpenHashSet IN_FLIGHT_POINTS = new LongOpenHashSet(256);

    static {
        ENTITY_CACHE.defaultReturnValue(MISSING);
        BLOCK_ENTITY_CACHE.defaultReturnValue(MISSING);
        POINT_CACHE.defaultReturnValue(MISSING);
    }

    private static final ConcurrentLinkedQueue<OcclusionTask> TASK_QUEUE = new ConcurrentLinkedQueue<>();
    private static final ConcurrentLinkedQueue<OcclusionResult> RESULT_QUEUE = new ConcurrentLinkedQueue<>();
    private static final AtomicInteger PENDING_TASKS = new AtomicInteger(0);
    private static final AtomicBoolean WORKER_STARTED = new AtomicBoolean(false);
    private static final AtomicLong GENERATION = new AtomicLong(1L);

    private static volatile CameraSnapshot currentSnapshot = CameraSnapshot.EMPTY;

    // Render-thread-only per-frame state (pendingClearOnRenderThread is written from any thread)
    private static long frameNowMs = System.currentTimeMillis();
    private static double frameCamX;
    private static double frameCamY;
    private static double frameCamZ;
    private static int activeLevelIdentity;
    private static volatile boolean pendingClearOnRenderThread;

    private AsyncOcclusionManager() {
    }

    public static void ensureWorkerStarted() {
        if (WORKER_STARTED.compareAndSet(false, true)) {
            int workerCount = LudicrousBootstrap.hardwareProfile().recommendedOcclusionWorkers();
            int priority = workerCount > 1 ? Thread.NORM_PRIORITY - 2 : Thread.MIN_PRIORITY + 1;
            for (int i = 0; i < workerCount; i++) {
                String name = workerCount == 1 ? "Ludicrous-Occlusion" : "Ludicrous-Occlusion-" + (i + 1);
                Thread worker = new Thread(AsyncOcclusionManager::workerLoop, name);
                worker.setDaemon(true);
                worker.setPriority(priority);
                worker.start();
            }
        }
    }

    /**
     * Thread-safe cache invalidation request (safe from any thread, e.g. config save or disconnect).
     * Immediately bumps generation and releases {@link ClientLevel} reference (Audit H2).
     */
    public static void clearCaches() {
        GENERATION.incrementAndGet();
        currentSnapshot = CameraSnapshot.EMPTY;
        TASK_QUEUE.clear();
        RESULT_QUEUE.clear();
        PENDING_TASKS.set(0);
        pendingClearOnRenderThread = true;
    }

    /**
     * Fallback per-frame refresh for callers (such as {@code ParticleOcclusionMixin}) that may still
     * run when {@code BlockEntityOcclusionMixin} yielded to EntityCulling.
     */
    public static void ensureFrameUpdated(double camX, double camY, double camZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return;
        }
        int levelId = System.identityHashCode(mc.level);
        double ddx = camX - frameCamX;
        double ddy = camY - frameCamY;
        double ddz = camZ - frameCamZ;
        if (activeLevelIdentity != levelId
            || (ddx * ddx + ddy * ddy + ddz * ddz) > 64.0
            || System.currentTimeMillis() - frameNowMs > 16L) {
            beginFrame(mc.level, camX, camY, camZ);
        }
    }

    /**
     * Called ONCE per frame on the render thread before entity/block-entity/particle extraction.
     * Refreshes the immutable camera snapshot, drains completed worker results into the primitive
     * render-thread maps, and avoids per-entity {@code System.currentTimeMillis()} overhead (Audit H3).
     */
    public static void beginFrame(ClientLevel level, double camX, double camY, double camZ) {
        if (pendingClearOnRenderThread) {
            clearRenderThreadMaps();
            pendingClearOnRenderThread = false;
        }

        if (level == null) {
            if (activeLevelIdentity != 0) {
                activeLevelIdentity = 0;
                clearCaches();
                clearRenderThreadMaps();
                pendingClearOnRenderThread = false;
            }
            return;
        }

        frameNowMs = System.currentTimeMillis();
        int levelId = System.identityHashCode(level);
        boolean levelChanged = levelId != activeLevelIdentity;

        double ddx = camX - frameCamX;
        double ddy = camY - frameCamY;
        double ddz = camZ - frameCamZ;
        double movedSq = ddx * ddx + ddy * ddy + ddz * ddz;

        CameraSnapshot prev = currentSnapshot;
        if (levelChanged || prev.levelRef().get() != level) {
            activeLevelIdentity = levelId;
            clearRenderThreadMaps();
            TASK_QUEUE.clear();
            RESULT_QUEUE.clear();
            PENDING_TASKS.set(0);
            long gen = GENERATION.incrementAndGet();
            currentSnapshot = new CameraSnapshot(new WeakReference<>(level), levelId, camX, camY, camZ, gen);
        } else if (movedSq > 64.0) {
            // Genuine teleport (> 8 blocks in a single frame): invalidate immediately so no pop-in occurs
            clearRenderThreadMaps();
            TASK_QUEUE.clear();
            RESULT_QUEUE.clear();
            PENDING_TASKS.set(0);
            long gen = GENERATION.incrementAndGet();
            currentSnapshot = new CameraSnapshot(prev.levelRef(), levelId, camX, camY, camZ, gen);
        } else if (movedSq > 0.0) {
            long gen = prev.generation();
            if (movedSq > 9.0) {
                // Fast movement (> 3 blocks/frame, e.g., elytra): bump generation so stale in-flight traces drop cleanly
                gen = GENERATION.incrementAndGet();
                IN_FLIGHT_ENTITIES.clear();
                IN_FLIGHT_BLOCK_ENTITIES.clear();
                IN_FLIGHT_POINTS.clear();
            }
            // Reuse existing WeakReference<ClientLevel> instead of allocating a new one every frame
            currentSnapshot = new CameraSnapshot(prev.levelRef(), levelId, camX, camY, camZ, gen);
        }

        frameCamX = camX;
        frameCamY = camY;
        frameCamZ = camZ;

        drainWorkerResults();
    }

    private static void clearRenderThreadMaps() {
        ENTITY_CACHE.clear();
        BLOCK_ENTITY_CACHE.clear();
        POINT_CACHE.clear();
        IN_FLIGHT_ENTITIES.clear();
        IN_FLIGHT_BLOCK_ENTITIES.clear();
        IN_FLIGHT_POINTS.clear();
    }

    private static void drainWorkerResults() {
        long activeGen = currentSnapshot.generation();
        OcclusionResult res;
        int drained = 0;
        while (drained < 2048 && (res = RESULT_QUEUE.poll()) != null) {
            drained++;
            if (res.generation != activeGen) {
                continue;
            }
            switch (res.kind) {
                case KIND_ENTITY -> {
                    IN_FLIGHT_ENTITIES.remove(res.entityId);
                    if (ENTITY_CACHE.size() > MAX_CACHE_ENTRIES) {
                        ENTITY_CACHE.clear();
                    }
                    ENTITY_CACHE.put(res.entityId, res.packed);
                }
                case KIND_BLOCK_ENTITY -> {
                    IN_FLIGHT_BLOCK_ENTITIES.remove(res.posKey);
                    if (BLOCK_ENTITY_CACHE.size() > MAX_CACHE_ENTRIES) {
                        BLOCK_ENTITY_CACHE.clear();
                    }
                    BLOCK_ENTITY_CACHE.put(res.posKey, res.packed);
                }
                case KIND_POINT -> {
                    IN_FLIGHT_POINTS.remove(res.posKey);
                    if (POINT_CACHE.size() > MAX_CACHE_ENTRIES) {
                        POINT_CACHE.clear();
                    }
                    POINT_CACHE.put(res.posKey, res.packed);
                }
            }
        }
    }

    public static boolean isEntityOccluded(Entity entity, double camX, double camY, double camZ) {
        if (!LudicrousBootstrap.asyncOcclusionActive || entity == null) {
            return false;
        }
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (isExemptEntity(entity, camX, camY, camZ, cfg)) {
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.level == null) {
            return false;
        }
        if (entity == mc.player || entity == mc.getCameraEntity() || entity.isPassengerOfSameVehicle(mc.player)) {
            return false;
        }

        // Keep horizontal padding tight (0.05) and NEVER expand minY below feet (box.minY),
        // preventing standing mobs from poking rays into the solid floor block beneath them.
        AABB box = entity.getBoundingBox();
        double minX = box.minX - 0.05;
        double minY = box.minY;
        double minZ = box.minZ - 0.05;
        double maxX = box.maxX + 0.05;
        double maxY = box.maxY + 0.05;
        double maxZ = box.maxZ + 0.05;

        double safeR = cfg.culling.closeSafetyRadius;
        double closestDistSq = VoxelDdaRaytracer.distanceSqToBox(
            camX, camY, camZ,
            minX, minY, minZ, maxX, maxY, maxZ
        );
        if (closestDistSq <= safeR * safeR) {
            return false;
        }
        double maxDist = cfg.culling.occlusionTraceDistance;
        if (closestDistSq > maxDist * maxDist) {
            return false;
        }

        ensureWorkerStarted();
        if (activeLevelIdentity != System.identityHashCode(mc.level)) {
            beginFrame(mc.level, camX, camY, camZ);
        }

        int id = entity.getId();
        long packed = ENTITY_CACHE.get(id);
        long now = frameNowMs;
        if (packed != MISSING) {
            long ts = unpackTimestamp(packed);
            boolean occluded = unpackOccluded(packed);
            if (now - ts <= RESULT_TTL_MS) {
                return occluded;
            }
            enqueueEntity(id, minX, minY, minZ, maxX, maxY, maxZ);
            return occluded && (now - ts <= RESULT_TTL_MS * 2L);
        }

        enqueueEntity(id, minX, minY, minZ, maxX, maxY, maxZ);
        return false;
    }

    public static boolean isBlockEntityOccluded(BlockEntity blockEntity, Vec3 cameraPos) {
        if (!LudicrousBootstrap.blockEntityOcclusionActive || cameraPos == null || blockEntity == null) {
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
        double minX = pos.getX();
        double minY = pos.getY();
        double minZ = pos.getZ();
        double maxX = minX + 1.0;
        double maxY = minY + 1.0;
        double maxZ = minZ + 1.0;

        // Expand occlusion bounds ONLY along the true geometry of multi-block vanilla block entities
        if (blockEntity instanceof ChestBlockEntity) {
            BlockState state = blockEntity.getBlockState();
            if (state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
                Direction connected = ChestBlock.getConnectedDirection(state);
                int dx = connected.getStepX();
                int dz = connected.getStepZ();
                if (dx < 0) minX += dx; else maxX += dx;
                if (dz < 0) minZ += dz; else maxZ += dz;
            }
        } else if (blockEntity instanceof BannerBlockEntity) {
            if (blockEntity.getBlockState().getBlock() instanceof WallBannerBlock) {
                minY -= 1.0;
            } else {
                maxY += 1.0;
            }
        } else if (blockEntity instanceof EnchantingTableBlockEntity) {
            maxY += 0.85;
        } else if (blockEntity instanceof ShulkerBoxBlockEntity) {
            BlockState state = blockEntity.getBlockState();
            if (state.hasProperty(ShulkerBoxBlock.FACING)) {
                Direction dir = state.getValue(ShulkerBoxBlock.FACING);
                int dx = dir.getStepX();
                int dy = dir.getStepY();
                int dz = dir.getStepZ();
                if (dx < 0) minX -= 0.5; else if (dx > 0) maxX += 0.5;
                if (dy < 0) minY -= 0.5; else if (dy > 0) maxY += 0.5;
                if (dz < 0) minZ -= 0.5; else if (dz > 0) maxZ += 0.5;
            }
        }

        LudicrousConfig cfg = LudicrousBootstrap.config();
        double safeR = cfg.culling.closeSafetyRadius;
        double closestDistSq = VoxelDdaRaytracer.distanceSqToBox(
            cameraPos.x, cameraPos.y, cameraPos.z,
            minX, minY, minZ, maxX, maxY, maxZ
        );
        if (closestDistSq <= safeR * safeR) {
            return false;
        }
        double maxDist = cfg.culling.occlusionTraceDistance;
        if (closestDistSq > maxDist * maxDist) {
            return false;
        }

        ensureWorkerStarted();
        if (activeLevelIdentity != System.identityHashCode(mc.level)) {
            beginFrame(mc.level, cameraPos.x, cameraPos.y, cameraPos.z);
        }

        long key = pos.asLong();
        long packed = BLOCK_ENTITY_CACHE.get(key);
        long now = frameNowMs;
        if (packed != MISSING) {
            long ts = unpackTimestamp(packed);
            boolean occluded = unpackOccluded(packed);
            if (now - ts <= RESULT_TTL_MS) {
                return occluded;
            }
            enqueueBlockEntity(key, minX, minY, minZ, maxX, maxY, maxZ);
            return occluded && (now - ts <= RESULT_TTL_MS * 2L);
        }

        enqueueBlockEntity(key, minX, minY, minZ, maxX, maxY, maxZ);
        return false;
    }

    /**
     * 100% async particle point-occlusion check (Audit H1).
     * The render thread NEVER raytraces — uncached voxels queue off-thread and default to visible,
     * completely eliminating frame-time p99.5 spikes during dungeon/boss particle storms.
     */
    public static boolean isParticleOccluded(double x, double y, double z, double camX, double camY, double camZ) {
        if (!LudicrousBootstrap.particleOcclusionActive) {
            return false;
        }
        LudicrousConfig cfg = LudicrousBootstrap.config();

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

        int bx = floorInt(x);
        int by = floorInt(y);
        int bz = floorInt(z);
        long key = BlockPos.asLong(bx, by, bz);

        long packed = POINT_CACHE.get(key);
        long now = frameNowMs;
        if (packed != MISSING) {
            long ts = unpackTimestamp(packed);
            boolean occluded = unpackOccluded(packed);
            if (now - ts <= PARTICLE_TTL_MS) {
                return occluded;
            }
            enqueuePoint(key, bx, by, bz);
            return occluded && (now - ts <= PARTICLE_TTL_MS * 2L);
        }

        ensureWorkerStarted();
        enqueuePoint(key, bx, by, bz);
        return false;
    }

    private static boolean isExemptEntity(Entity entity, double camX, double camY, double camZ, LudicrousConfig cfg) {
        if (cfg.culling.exemptGlowingEntities && entity.isCurrentlyGlowing()) {
            return true;
        }
        if (entity instanceof EnderDragon || entity instanceof WitherBoss) {
            return true;
        }
        // Leashed entities render a visible leash line extending well beyond their body AABB (Audit M2)
        if (entity instanceof Leashable leashable && leashable.isLeashed()) {
            return true;
        }
        if (cfg.hypixel.skyblockModSafetyExemptions && entity.hasCustomName() && entity.isInvisible()) {
            // Measure against live (camX, camY, camZ), never stale coordinates (Audit H3)
            double dx = entity.getX() - camX;
            double dy = entity.getY() - camY;
            double dz = entity.getZ() - camZ;
            if (dx * dx + dy * dy + dz * dz < 256.0) {
                return true;
            }
        }
        return false;
    }

    private static boolean isExemptBlockEntity(BlockEntity blockEntity) {
        if (blockEntity instanceof BeaconBlockEntity
            || blockEntity instanceof TheEndGatewayBlockEntity
            || blockEntity instanceof StructureBlockEntity
            || blockEntity instanceof ConduitBlockEntity
            || blockEntity instanceof BellBlockEntity
            || blockEntity instanceof PistonMovingBlockEntity) {
            return true;
        }
        // Real conservative vanilla-only allowlist when Create/Flywheel is loaded (Audit M1, M9)
        if (LudicrousBootstrap.isCreateOrFlywheelLoaded()) {
            return !(blockEntity instanceof ChestBlockEntity
                || blockEntity instanceof EnderChestBlockEntity
                || blockEntity instanceof SignBlockEntity
                || blockEntity instanceof SkullBlockEntity
                || blockEntity instanceof BannerBlockEntity
                || blockEntity instanceof ShulkerBoxBlockEntity
                || blockEntity instanceof EnchantingTableBlockEntity);
        }
        return false;
    }

    private static void enqueueEntity(
        int id,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
        if (IN_FLIGHT_ENTITIES.size() > MAX_PENDING_TASKS) {
            IN_FLIGHT_ENTITIES.clear();
        }
        if (!IN_FLIGHT_ENTITIES.add(id)) {
            return;
        }
        if (PENDING_TASKS.get() >= MAX_PENDING_TASKS) {
            IN_FLIGHT_ENTITIES.remove(id);
            return;
        }
        PENDING_TASKS.incrementAndGet();
        TASK_QUEUE.offer(new OcclusionTask(
            KIND_ENTITY,
            id,
            0L,
            minX, minY, minZ,
            maxX, maxY, maxZ,
            currentSnapshot.generation()
        ));
    }

    private static void enqueueBlockEntity(
        long key,
        double minX, double minY, double minZ,
        double maxX, double maxY, double maxZ
    ) {
        if (IN_FLIGHT_BLOCK_ENTITIES.size() > MAX_PENDING_TASKS) {
            IN_FLIGHT_BLOCK_ENTITIES.clear();
        }
        if (!IN_FLIGHT_BLOCK_ENTITIES.add(key)) {
            return;
        }
        if (PENDING_TASKS.get() >= MAX_PENDING_TASKS) {
            IN_FLIGHT_BLOCK_ENTITIES.remove(key);
            return;
        }
        PENDING_TASKS.incrementAndGet();
        TASK_QUEUE.offer(new OcclusionTask(
            KIND_BLOCK_ENTITY,
            0,
            key,
            minX, minY, minZ,
            maxX, maxY, maxZ,
            currentSnapshot.generation()
        ));
    }

    private static void enqueuePoint(long key, int bx, int by, int bz) {
        if (IN_FLIGHT_POINTS.size() > MAX_PENDING_TASKS) {
            IN_FLIGHT_POINTS.clear();
        }
        if (!IN_FLIGHT_POINTS.add(key)) {
            return;
        }
        if (PENDING_TASKS.get() >= MAX_PENDING_TASKS) {
            IN_FLIGHT_POINTS.remove(key);
            return;
        }
        PENDING_TASKS.incrementAndGet();
        TASK_QUEUE.offer(new OcclusionTask(
            KIND_POINT,
            0,
            key,
            bx + 0.5, by + 0.5, bz + 0.5,
            bx + 0.5, by + 0.5, bz + 0.5,
            currentSnapshot.generation()
        ));
    }

    private static void workerLoop() {
        while (true) {
            OcclusionTask task = null;
            try {
                task = TASK_QUEUE.poll();
                if (task == null) {
                    if (PENDING_TASKS.get() < 0) {
                        PENDING_TASKS.set(0);
                    }
                    Thread.sleep(3L);
                    continue;
                }
                PENDING_TASKS.updateAndGet(v -> v > 0 ? v - 1 : 0);

                CameraSnapshot snap = currentSnapshot;
                if (task.generation != snap.generation) {
                    continue;
                }
                ClientLevel level = snap.levelRef.get();
                if (level == null) {
                    continue;
                }

                LudicrousConfig cfg = LudicrousBootstrap.config();
                boolean occluded;
                if (task.kind == KIND_POINT) {
                    double dx = task.minX - snap.camX;
                    double dy = task.minY - snap.camY;
                    double dz = task.minZ - snap.camZ;
                    int maxSteps = Math.min(256, (int) Math.ceil(Math.sqrt(dx * dx + dy * dy + dz * dz) * 1.5) + 2);
                    occluded = VoxelDdaRaytracer.isPointOccluded(
                        snap.camX, snap.camY, snap.camZ,
                        task.minX, task.minY, task.minZ,
                        maxSteps,
                        (bx, by, bz) -> isOpaqueFullBlockSafe(level, bx, by, bz),
                        false
                    );
                } else {
                    occluded = VoxelDdaRaytracer.isBoxOccluded(
                        snap.camX, snap.camY, snap.camZ,
                        task.minX, task.minY, task.minZ,
                        task.maxX, task.maxY, task.maxZ,
                        cfg.culling.closeSafetyRadius,
                        cfg.culling.occlusionTraceDistance,
                        (bx, by, bz) -> isOpaqueFullBlockSafe(level, bx, by, bz),
                        task.kind == KIND_ENTITY
                    );
                }

                if (currentSnapshot.generation == task.generation) {
                    long packed = packResult(System.currentTimeMillis(), occluded);
                    RESULT_QUEUE.offer(new OcclusionResult(task.kind, task.entityId, task.posKey, packed, task.generation));
                }
            } catch (Throwable ignored) {
                // Never crash the occlusion background thread on concurrent chunk unload/palette resize;
                // emit a conservative visible result so the key is removed from IN_FLIGHT_*.
                if (task != null && currentSnapshot.generation == task.generation) {
                    long packed = packResult(System.currentTimeMillis(), false);
                    RESULT_QUEUE.offer(new OcclusionResult(task.kind, task.entityId, task.posKey, packed, task.generation));
                }
            }
        }
    }

    /**
     * Lock-free, non-blocking chunk opacity lookup safe from both render and background threads.
     * Conservatively returns {@code false} for out-of-bounds, unloaded chunks, or non-solid blocks.
     */
    public static boolean isOpaqueFullBlockSafe(ClientLevel level, int bx, int by, int bz) {
        if (level == null || by < level.getMinY() || by > level.getMaxY()) {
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

    private static int floorInt(double v) {
        int i = (int) v;
        return v < i ? i - 1 : i;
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
