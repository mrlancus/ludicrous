package com.ludicrous.mixin.server.tick.hopper;

import com.ludicrous.server.tick.InventoryChangeTracker;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Ensures {@code clearContent()} and {@code removeItemNoUpdate(int)} on any container block entity
 * (including hoppers) bump the monotonic {@link InventoryChangeTracker} version (Audit C5).
 */
@Mixin(BaseContainerBlockEntity.class)
public abstract class BaseContainerChangeTrackerMixin {
    @Inject(method = "clearContent", at = @At("HEAD"))
    private void ludicrous$onClearContent(CallbackInfo ci) {
        if (this instanceof InventoryChangeTracker tracker) {
            tracker.ludicrous$markInventoryChanged();
        }
    }

    @Inject(method = "removeItemNoUpdate", at = @At("HEAD"))
    private void ludicrous$onRemoveItemNoUpdate(int slot, CallbackInfoReturnable<ItemStack> cir) {
        if (this instanceof InventoryChangeTracker tracker) {
            tracker.ludicrous$markInventoryChanged();
        }
    }
}
