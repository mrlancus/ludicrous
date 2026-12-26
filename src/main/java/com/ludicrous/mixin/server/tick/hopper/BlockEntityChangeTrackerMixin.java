package com.ludicrous.mixin.server.tick.hopper;

import com.ludicrous.server.tick.InventoryChangeTracker;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Tracks a monotonic mutation version on every {@link BlockEntity} whenever {@link #setChanged()}
 * runs so idle hoppers can safely cache full/empty state with 100% vanilla parity.
 * Auto-yields if Lithium is installed.
 */
@Mixin(BlockEntity.class)
public abstract class BlockEntityChangeTrackerMixin implements InventoryChangeTracker {
    @Unique
    private long ludicrous$changeVersion = 1L;

    @Inject(method = "setChanged()V", at = @At("HEAD"))
    private void ludicrous$incrementChangeVersion(CallbackInfo ci) {
        this.ludicrous$changeVersion++;
    }

    @Override
    public long ludicrous$getChangeVersion() {
        return this.ludicrous$changeVersion;
    }

    @Override
    public void ludicrous$markInventoryChanged() {
        this.ludicrous$changeVersion++;
    }
}
