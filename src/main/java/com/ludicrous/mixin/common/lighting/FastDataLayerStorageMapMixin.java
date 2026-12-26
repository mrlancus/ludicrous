package com.ludicrous.mixin.common.lighting;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.lighting.DataLayerStorageMap;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Arrays;

/**
 * Replaces vanilla's thrashing 2-entry linear shift cache in {@link DataLayerStorageMap#getLayer}
 * with a 64-slot direct-mapped section cache (covering a 4x4x4 section cube in O(1) with zero
 * shifting and zero {@code Long2ObjectOpenHashMap} probing during 3D light propagation).
 * Auto-yields if ScalableLux/Starlight/Phosphor is installed.
 */
@Mixin(DataLayerStorageMap.class)
public abstract class FastDataLayerStorageMapMixin {
    @Shadow
    private boolean cacheEnabled;

    @Shadow
    @Final
    protected Long2ObjectOpenHashMap<DataLayer> map;

    @Unique
    private static final int LUDICROUS_SECTION_CACHE_SIZE = 64;
    @Unique
    private static final int LUDICROUS_SECTION_CACHE_MASK = LUDICROUS_SECTION_CACHE_SIZE - 1;

    @Unique
    private final long[] ludicrous$sectionKeys = new long[LUDICROUS_SECTION_CACHE_SIZE];
    @Unique
    private final DataLayer[] ludicrous$sectionLayers = new DataLayer[LUDICROUS_SECTION_CACHE_SIZE];
    @Unique
    private boolean ludicrous$sectionCacheReady;

    @Unique
    private static int ludicrous$slotForKey(long sectionKey) {
        long mixed = sectionKey ^ (sectionKey >>> 20) ^ (sectionKey >>> 42);
        return ((int) mixed) & LUDICROUS_SECTION_CACHE_MASK;
    }

    @Unique
    private void ludicrous$resetSectionCache() {
        Arrays.fill(this.ludicrous$sectionKeys, Long.MAX_VALUE);
        Arrays.fill(this.ludicrous$sectionLayers, null);
        this.ludicrous$sectionCacheReady = true;
    }

    @Inject(method = "getLayer", at = @At("HEAD"), cancellable = true)
    private void ludicrous$directMappedGetLayer(long sectionKey, CallbackInfoReturnable<DataLayer> cir) {
        if (!this.cacheEnabled
            || !LudicrousBootstrap.isMasterEnabled()
            || !LudicrousBootstrap.config().memory.fastLightEngine) {
            return;
        }
        if (!this.ludicrous$sectionCacheReady) {
            ludicrous$resetSectionCache();
        }
        int slot = ludicrous$slotForKey(sectionKey);
        if (this.ludicrous$sectionKeys[slot] == sectionKey) {
            cir.setReturnValue(this.ludicrous$sectionLayers[slot]);
            return;
        }
        DataLayer layer = this.map.get(sectionKey);
        this.ludicrous$sectionKeys[slot] = sectionKey;
        this.ludicrous$sectionLayers[slot] = layer;
        cir.setReturnValue(layer);
    }

    @Inject(method = "clearCache", at = @At("TAIL"))
    private void ludicrous$onClearCache(CallbackInfo ci) {
        if (this.ludicrous$sectionCacheReady) {
            ludicrous$resetSectionCache();
        }
    }

    @Inject(method = "disableCache", at = @At("TAIL"))
    private void ludicrous$onDisableCache(CallbackInfo ci) {
        if (this.ludicrous$sectionCacheReady) {
            ludicrous$resetSectionCache();
        }
    }

    @Inject(method = "setLayer", at = @At("TAIL"))
    private void ludicrous$onSetLayer(long sectionKey, DataLayer layer, CallbackInfo ci) {
        if (this.ludicrous$sectionCacheReady) {
            int slot = ludicrous$slotForKey(sectionKey);
            if (this.ludicrous$sectionKeys[slot] == sectionKey) {
                this.ludicrous$sectionLayers[slot] = layer;
            }
        }
    }

    @Inject(method = "removeLayer", at = @At("TAIL"))
    private void ludicrous$onRemoveLayer(long sectionKey, CallbackInfoReturnable<DataLayer> cir) {
        if (this.ludicrous$sectionCacheReady) {
            int slot = ludicrous$slotForKey(sectionKey);
            if (this.ludicrous$sectionKeys[slot] == sectionKey) {
                this.ludicrous$sectionKeys[slot] = Long.MAX_VALUE;
                this.ludicrous$sectionLayers[slot] = null;
            }
        }
    }

    @Inject(method = "copyDataLayer", at = @At("TAIL"))
    private void ludicrous$onCopyDataLayer(long sectionKey, CallbackInfoReturnable<DataLayer> cir) {
        if (this.ludicrous$sectionCacheReady) {
            int slot = ludicrous$slotForKey(sectionKey);
            if (this.ludicrous$sectionKeys[slot] == sectionKey) {
                this.ludicrous$sectionLayers[slot] = cir.getReturnValue();
            }
        }
    }
}
