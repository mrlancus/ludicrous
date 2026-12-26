package com.ludicrous.mixin.server.tick.randomtick;

import com.ludicrous.server.tick.RandomTickBitmask;
import com.ludicrous.server.tick.RandomTickSectionView;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Maintains a strictly LAZY 512-byte {@link RandomTickBitmask} on {@link LevelChunkSection}
 * instances that actually undergo server random ticking (0 CPU and 0 RAM during chunk loading
 * or on client chunks, Audit M3). Auto-yields if Lithium is installed.
 */
@Mixin(LevelChunkSection.class)
public abstract class LevelChunkSectionBitmaskMixin implements RandomTickSectionView {
    @Shadow
    @Final
    private PalettedContainer<BlockState> states;

    @Shadow
    public abstract boolean isRandomlyTicking();

    @Unique
    private RandomTickBitmask ludicrous$randomTickMask;

    @Unique
    private boolean ludicrous$maskValid;

    @Inject(
        method = "setBlockState(IIILnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
        at = @At("RETURN")
    )
    private void ludicrous$updateBitmaskOnSetBlockState(
        int x,
        int y,
        int z,
        BlockState newState,
        boolean lock,
        CallbackInfoReturnable<BlockState> cir
    ) {
        if (!this.ludicrous$maskValid) {
            return;
        }
        boolean ticking = isStateRandomlyTicking(newState);
        if (ticking && this.ludicrous$randomTickMask == null) {
            this.ludicrous$randomTickMask = new RandomTickBitmask();
        }
        if (this.ludicrous$randomTickMask != null) {
            this.ludicrous$randomTickMask.set(x, y, z, ticking);
            if (this.ludicrous$randomTickMask.isEmpty()) {
                this.ludicrous$randomTickMask = null;
            }
        }
    }

    @Inject(method = "recalcBlockCounts", at = @At("TAIL"))
    private void ludicrous$invalidateBitmaskOnRecalc(CallbackInfo ci) {
        // O(1) lazy invalidation — never run a 4096-block scan during chunk load (Audit M3)
        this.ludicrous$randomTickMask = null;
        this.ludicrous$maskValid = false;
    }

    @Inject(method = "read", at = @At("TAIL"))
    private void ludicrous$invalidateBitmaskOnRead(FriendlyByteBuf buffer, CallbackInfo ci) {
        this.ludicrous$randomTickMask = null;
        this.ludicrous$maskValid = false;
    }

    @Override
    public boolean ludicrous$ensureRandomTickBitmaskReady() {
        if (this.ludicrous$maskValid) {
            return true;
        }
        if (!this.isRandomlyTicking()) {
            this.ludicrous$randomTickMask = null;
            this.ludicrous$maskValid = true;
            return true;
        }
        RandomTickBitmask mask = new RandomTickBitmask();
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState state = this.states.get(x, y, z);
                    if (isStateRandomlyTicking(state)) {
                        mask.set(x, y, z, true);
                    }
                }
            }
        }
        this.ludicrous$randomTickMask = mask.isEmpty() ? null : mask;
        this.ludicrous$maskValid = true;
        return true;
    }

    @Override
    public boolean ludicrous$isRandomTickBitmaskReady() {
        return this.ludicrous$maskValid;
    }

    @Override
    public boolean ludicrous$mayRandomTickAt(int localX, int localY, int localZ) {
        RandomTickBitmask mask = this.ludicrous$randomTickMask;
        return mask != null && mask.get(localX, localY, localZ);
    }

    @Unique
    private static boolean isStateRandomlyTicking(BlockState state) {
        return state != null && (state.isRandomlyTicking() || state.getFluidState().isRandomlyTicking());
    }
}
