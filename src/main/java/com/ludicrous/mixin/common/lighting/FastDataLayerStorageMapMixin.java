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
 * with a true collision-free 4x4x4 (64-slot) direct-mapped section cache.
 * Never caches {@code null} layers (preserving exact vanilla parity) and auto-yields to
 * ScalableLux/Starlight/Phosphor/Moonrise.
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
    private final long[] ludicrous$sectionKeys = new long[LUDICROUS_SECTION_CACHE_SIZE];
    @Unique
    private final DataLayer[] ludicrous$sectionLayers = new DataLayer[LUDICROUS_SECTION_CACHE_SIZE];

    /**
     * Packs 2 bits of each axis from {@code SectionPos.asLong(x, y, z)} (y in bits 0..19,
     * z in bits 20..41, x in bits 42..63) so a full 4x4x4 3D section neighborhood maps
     * collision-free onto the 64 slots!
     */
    @Unique
    private static int ludicrous$slotForKey(long sectionKey) {
        return ((int) (sectionKey & 3L))
            | (((int) ((sectionKey >>> 20) & 3L)) << 2)
            | (((int) ((sectionKey >>> 42) & 3L)) << 4);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void ludicrous$initSectionCache(CallbackInfo ci) {
        Arrays.fill(this.ludicrous$sectionKeys, Long.MAX_VALUE);
    }

    @Unique
    private void ludicrous$resetSectionCache() {
        Arrays.fill(this.ludicrous$sectionKeys, Long.MAX_VALUE);
        Arrays.fill(this.ludicrous$sectionLayers, null);
    }

    @Inject(method = "getLayer", at = @At("HEAD"), cancellable = true)
    private void ludicrous$directMappedGetLayer(long sectionKey, CallbackInfoReturnable<DataLayer> cir) {
        if (!this.cacheEnabled || !LudicrousBootstrap.fastLightActive) {
            return;
        }
        int slot = ludicrous$slotForKey(sectionKey);
        DataLayer cached = this.ludicrous$sectionLayers[slot];
        if (cached != null && this.ludicrous$sectionKeys[slot] == sectionKey) {
            cir.setReturnValue(cached);
            return;
        }
        DataLayer layer = this.map.get(sectionKey);
        if (layer != null) {
            this.ludicrous$sectionKeys[slot] = sectionKey;
            this.ludicrous$sectionLayers[slot] = layer;
        }
        cir.setReturnValue(layer);
    }

    @Inject(method = "clearCache", at = @At("TAIL"))
    private void ludicrous$onClearCache(CallbackInfo ci) {
        ludicrous$resetSectionCache();
    }

    @Inject(method = "disableCache", at = @At("TAIL"))
    private void ludicrous$onDisableCache(CallbackInfo ci) {
        ludicrous$resetSectionCache();
    }

    @Inject(method = "setLayer", at = @At("TAIL"))
    private void ludicrous$onSetLayer(long sectionKey, DataLayer layer, CallbackInfo ci) {
        int slot = ludicrous$slotForKey(sectionKey);
        if (this.ludicrous$sectionKeys[slot] == sectionKey) {
            this.ludicrous$sectionLayers[slot] = layer;
            if (layer == null) {
                this.ludicrous$sectionKeys[slot] = Long.MAX_VALUE;
            }
        }
    }

    @Inject(method = "removeLayer", at = @At("TAIL"))
    private void ludicrous$onRemoveLayer(long sectionKey, CallbackInfoReturnable<DataLayer> cir) {
        int slot = ludicrous$slotForKey(sectionKey);
        if (this.ludicrous$sectionKeys[slot] == sectionKey) {
            this.ludicrous$sectionKeys[slot] = Long.MAX_VALUE;
            this.ludicrous$sectionLayers[slot] = null;
        }
    }

    @Inject(method = "copyDataLayer", at = @At("TAIL"))
    private void ludicrous$onCopyDataLayer(long sectionKey, CallbackInfoReturnable<DataLayer> cir) {
        int slot = ludicrous$slotForKey(sectionKey);
        if (this.ludicrous$sectionKeys[slot] == sectionKey) {
            this.ludicrous$sectionLayers[slot] = cir.getReturnValue();
        }
    }
}
