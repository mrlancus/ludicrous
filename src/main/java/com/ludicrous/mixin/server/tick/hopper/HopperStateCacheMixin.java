package com.ludicrous.mixin.server.tick.hopper;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.server.tick.InventoryChangeTracker;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches {@link HopperBlockEntity#inventoryFull()} against both the hopper's monotonic mutation
 * version AND a lightweight 5-slot count snapshot so even direct external {@code ItemStack#shrink/grow}
 * mutations or {@code loadAdditional} / {@code clearContent} / {@code removeItemNoUpdate} calls
 * can never produce a stale hopper state (Audit C5, H8). Auto-yields if Lithium is installed.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperStateCacheMixin {
    @Shadow
    private NonNullList<ItemStack> items;

    @Unique
    private long ludicrous$cachedFullVersion = -1L;

    @Unique
    private boolean ludicrous$cachedFullResult;

    @Unique
    private int ludicrous$cachedCountFingerprint;

    @Inject(method = "setItem", at = @At("HEAD"))
    private void ludicrous$onSetItem(int slot, ItemStack stack, CallbackInfo ci) {
        ((InventoryChangeTracker) this).ludicrous$markInventoryChanged();
    }

    @Inject(method = "removeItem", at = @At("HEAD"))
    private void ludicrous$onRemoveItem(int slot, int amount, CallbackInfoReturnable<ItemStack> cir) {
        ((InventoryChangeTracker) this).ludicrous$markInventoryChanged();
    }

    @Inject(method = "setItems", at = @At("HEAD"))
    private void ludicrous$onSetItems(NonNullList<ItemStack> items, CallbackInfo ci) {
        ((InventoryChangeTracker) this).ludicrous$markInventoryChanged();
    }

    @Inject(method = "loadAdditional", at = @At("TAIL"))
    private void ludicrous$onLoadAdditional(ValueInput input, CallbackInfo ci) {
        ((InventoryChangeTracker) this).ludicrous$markInventoryChanged();
    }

    @Inject(method = "inventoryFull", at = @At("HEAD"), cancellable = true)
    private void ludicrous$returnCachedInventoryFull(CallbackInfoReturnable<Boolean> cir) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().server.hopperInventoryCaching) {
            return;
        }
        long ver = ((InventoryChangeTracker) this).ludicrous$getChangeVersion();
        if (ver == this.ludicrous$cachedFullVersion
            && ludicrous$computeCountFingerprint(this.items) == this.ludicrous$cachedCountFingerprint) {
            LudicrousBootstrap.metrics().recordSkippedIdleHopperTick();
            cir.setReturnValue(this.ludicrous$cachedFullResult);
        }
    }

    @Inject(method = "inventoryFull", at = @At("RETURN"))
    private void ludicrous$storeCachedInventoryFull(CallbackInfoReturnable<Boolean> cir) {
        this.ludicrous$cachedFullVersion = ((InventoryChangeTracker) this).ludicrous$getChangeVersion();
        this.ludicrous$cachedCountFingerprint = ludicrous$computeCountFingerprint(this.items);
        this.ludicrous$cachedFullResult = cir.getReturnValueZ();
    }

    @Unique
    private static int ludicrous$computeCountFingerprint(NonNullList<ItemStack> items) {
        int hash = 1;
        int size = items.size();
        for (int i = 0; i < size; i++) {
            ItemStack s = items.get(i);
            hash = 31 * hash + (s.isEmpty() ? 0 : (s.getCount() * 17 + System.identityHashCode(s.getItem())));
        }
        return hash;
    }
}
