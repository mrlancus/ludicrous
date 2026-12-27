package com.ludicrous.mixin.server.tick.collision;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.core.SectionPos;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Replaces vanilla's O(loaded_sections_per_X) {@code LongAVLTreeSet#subSet} scan and iterator
 * allocation inside {@link EntitySectionStorage#forEachAccessibleNonEmptySection} with direct O(1)
 * {@code Long2ObjectMap} probes for normal entity AABB queries (<= 16 sections, >99.9% of queries).
 *
 * <p>Visits sections in the EXACT same unsigned {@code SectionPos.asLong} order as vanilla's
 * {@code LongAVLTreeSet} (non-negative Z/Y before negative Z/Y whenever a range crosses 0) for
 * 100% vanilla parity. Auto-yields if Lithium or Moonrise is installed.
 */
@Mixin(EntitySectionStorage.class)
public final class FastEntitySectionStorageMixin<T extends EntityAccess> {
    @Shadow
    @Final
    private Long2ObjectMap<EntitySection<T>> sections;

    @Inject(method = "forEachAccessibleNonEmptySection", at = @At("HEAD"), cancellable = true)
    private void ludicrous$directGridEntitySectionLookup(
        AABB bb,
        AbortableIterationConsumer<EntitySection<T>> output,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.entityCollisionBroadPhaseActive) {
            return;
        }
        int xMin = SectionPos.posToSectionCoord(bb.minX - 2.0);
        int yMin = SectionPos.posToSectionCoord(bb.minY - 4.0);
        int zMin = SectionPos.posToSectionCoord(bb.minZ - 2.0);
        int xMax = SectionPos.posToSectionCoord(bb.maxX + 2.0);
        int yMax = SectionPos.posToSectionCoord(bb.maxY + 0.0);
        int zMax = SectionPos.posToSectionCoord(bb.maxZ + 2.0);

        long xCount = (long) xMax - xMin + 1L;
        long yCount = (long) yMax - yMin + 1L;
        long zCount = (long) zMax - zMin + 1L;
        if (xCount <= 0L || yCount <= 0L || zCount <= 0L || xCount * yCount * zCount > 16L) {
            return;
        }

        // Exact unsigned SectionPos.asLong order: (x << 42) | ((z & 0x3FFFFF) << 20) | (y & 0xFFFFF).
        // Within each x, non-negative z (0..zMax) precedes negative z (zMin..-1), and within each z,
        // non-negative y (0..yMax) precedes negative y (yMin..-1).
        for (int x = xMin; x <= xMax; x++) {
            if (zMax >= 0) {
                int zStart = Math.max(0, zMin);
                for (int z = zStart; z <= zMax; z++) {
                    if (ludicrous$visitYRange(x, z, yMin, yMax, output)) {
                        ci.cancel();
                        return;
                    }
                }
            }
            if (zMin < 0) {
                int zEnd = Math.min(-1, zMax);
                for (int z = zMin; z <= zEnd; z++) {
                    if (ludicrous$visitYRange(x, z, yMin, yMax, output)) {
                        ci.cancel();
                        return;
                    }
                }
            }
        }
        ci.cancel();
    }

    @Unique
    private boolean ludicrous$visitYRange(
        int x,
        int z,
        int yMin,
        int yMax,
        AbortableIterationConsumer<EntitySection<T>> output
    ) {
        if (yMax >= 0) {
            int yStart = Math.max(0, yMin);
            for (int y = yStart; y <= yMax; y++) {
                EntitySection<T> section = this.sections.get(SectionPos.asLong(x, y, z));
                if (section != null && !section.isEmpty() && section.getStatus().isAccessible()
                    && output.accept(section).shouldAbort()) {
                    return true;
                }
            }
        }
        if (yMin < 0) {
            int yEnd = Math.min(-1, yMax);
            for (int y = yMin; y <= yEnd; y++) {
                EntitySection<T> section = this.sections.get(SectionPos.asLong(x, y, z));
                if (section != null && !section.isEmpty() && section.getStatus().isAccessible()
                    && output.accept(section).shouldAbort()) {
                    return true;
                }
            }
        }
        return false;
    }
}
