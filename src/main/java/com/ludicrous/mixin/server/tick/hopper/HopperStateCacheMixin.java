package com.ludicrous.mixin.server.tick.hopper;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.server.tick.InventoryChangeTracker;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches {@link HopperBlockEntity#inventoryFull()} against the hopper's monotonic mutation version,
 * eliminating redundant 5-slot scans on idle hoppers while keeping 100% vanilla transfer timing.
 * Auto-yields if Lithium is installed.
 */
@Mixin(HopperBlockEntity.class)
public abstract class HopperStateCacheMixin {
    @Unique
    private long ludicrous$cachedFullVersion = -1L;

    @Unique
    private boolean ludicrous$cachedFullResult;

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

    @Inject(method = "inventoryFull", at = @At("HEAD"), cancellable = true)
    private void ludicrous$returnCachedInventoryFull(CallbackInfoReturnable<Boolean> cir) {
        if (!LudicrousBootstrap.isMasterEnabled()) {
            return;
        }
        long ver = ((InventoryChangeTracker) this).ludicrous$getChangeVersion();
        if (ver == this.ludicrous$cachedFullVersion) {
            LudicrousBootstrap.metrics().recordSkippedIdleHopperTick();
            cir.setReturnValue(this.ludicrous$cachedFullResult);
        }
    }

    @Inject(method = "inventoryFull", at = @At("RETURN"))
    private void ludicrous$storeCachedInventoryFull(CallbackInfoReturnable<Boolean> cir) {
        this.ludicrous$cachedFullVersion = ((InventoryChangeTracker) this).ludicrous$getChangeVersion();
        this.ludicrous$cachedFullResult = cir.getReturnValueZ();
    }
}
