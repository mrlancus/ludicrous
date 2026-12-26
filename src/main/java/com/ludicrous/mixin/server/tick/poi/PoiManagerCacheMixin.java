package com.ludicrous.mixin.server.tick.poi;

import com.ludicrous.server.tick.PoiLookupCache;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Caches repeated {@link PoiManager#existsAtPosition} lookups with deterministic O(1) invalidation
 * whenever any POI is added, removed, claimed, or released. Auto-yields if Lithium is installed.
 */
@Mixin(PoiManager.class)
public abstract class PoiManagerCacheMixin {
    @Unique
    private final PoiLookupCache ludicrous$poiCache = new PoiLookupCache(1024);

    @Inject(method = "existsAtPosition", at = @At("HEAD"), cancellable = true)
    private void ludicrous$checkPoiCache(
        ResourceKey<PoiType> typeKey,
        BlockPos pos,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (!com.ludicrous.bootstrap.LudicrousBootstrap.isMasterEnabled() || typeKey == null || pos == null) {
            return;
        }
        Boolean cached = this.ludicrous$poiCache.get(typeKey, pos.asLong());
        if (cached != null) {
            cir.setReturnValue(cached);
        }
    }

    @Inject(method = "existsAtPosition", at = @At("RETURN"))
    private void ludicrous$storePoiCache(
        ResourceKey<PoiType> typeKey,
        BlockPos pos,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (typeKey != null && pos != null) {
            this.ludicrous$poiCache.put(typeKey, pos.asLong(), cir.getReturnValueZ());
        }
    }

    @Inject(method = "add", at = @At("HEAD"))
    private void ludicrous$invalidateOnAdd(BlockPos pos, Holder<PoiType> type, CallbackInfoReturnable<PoiRecord> cir) {
        this.ludicrous$poiCache.invalidateAll();
    }

    @Inject(method = "remove", at = @At("HEAD"))
    private void ludicrous$invalidateOnRemove(BlockPos pos, CallbackInfo ci) {
        this.ludicrous$poiCache.invalidateAll();
    }

    @Inject(method = "take", at = @At("RETURN"))
    private void ludicrous$invalidateOnTake(
        Predicate<Holder<PoiType>> typePredicate,
        BiPredicate<Holder<PoiType>, BlockPos> combinedPredicate,
        BlockPos pos,
        int radius,
        CallbackInfoReturnable<Optional<BlockPos>> cir
    ) {
        if (cir.getReturnValue().isPresent()) {
            this.ludicrous$poiCache.invalidateAll();
        }
    }

    @Inject(method = "release", at = @At("RETURN"))
    private void ludicrous$invalidateOnRelease(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) {
            this.ludicrous$poiCache.invalidateAll();
        }
    }
}
