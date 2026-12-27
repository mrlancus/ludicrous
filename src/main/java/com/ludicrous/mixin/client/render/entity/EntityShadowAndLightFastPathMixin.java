package com.ludicrous.mixin.client.render.entity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates per-entity {@code BlockPos} allocations in {@link EntityRenderer#getPackedLightCoords}
 * and optimizes {@link EntityRenderer#extractShadow} by skipping fully invisible entities and
 * caching chunk lookups across the 2x2 / 3x3 shadow footprint (instead of calling
 * {@code level.getChunk(pos)} on every single (x, z) block under every entity).
 */
@Mixin(EntityRenderer.class)
public abstract class EntityShadowAndLightFastPathMixin<T extends Entity, S extends EntityRenderState> {
    @Shadow
    protected abstract int getBlockLightLevel(T entity, BlockPos pos);

    @Shadow
    protected abstract int getSkyLightLevel(T entity, BlockPos pos);

    @Shadow
    protected abstract float getShadowRadius(S state);

    @Shadow
    protected abstract float getShadowStrength(S state);

    @Shadow
    private void extractShadowPiece(S state, Level level, float strength, BlockPos.MutableBlockPos pos, ChunkAccess chunk) {
        throw new AssertionError();
    }

    @Unique
    private static final ThreadLocal<BlockPos.MutableBlockPos> LUDICROUS_PROBE_POS =
        ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Unique
    private static final ThreadLocal<BlockPos.MutableBlockPos> LUDICROUS_SHADOW_POS =
        ThreadLocal.withInitial(BlockPos.MutableBlockPos::new);

    @Inject(method = "getPackedLightCoords", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocPackedLightCoords(
        T entity,
        float partialTick,
        CallbackInfoReturnable<Integer> cir
    ) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.entityShadowFastPath) {
            return;
        }
        Vec3 probe = entity.getLightProbePosition(partialTick);
        BlockPos.MutableBlockPos mutable = LUDICROUS_PROBE_POS.get();
        mutable.set(Mth.floor(probe.x), Mth.floor(probe.y), Mth.floor(probe.z));
        cir.setReturnValue(LightCoordsUtil.pack(
            this.getBlockLightLevel(entity, mutable),
            this.getSkyLightLevel(entity, mutable)
        ));
    }

    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
    private void ludicrous$fastExtractShadow(
        S state,
        Minecraft minecraft,
        Level level,
        CallbackInfo ci
    ) {
        if (!LudicrousBootstrap.isMasterEnabled() || !LudicrousBootstrap.config().render.entityShadowFastPath) {
            return;
        }

        // CRITICAL: EntityRenderState is reused across frames — always clear previous shadow quads first!
        state.shadowPieces.clear();

        // Match vanilla: skip shadows when entityShadows option is OFF or entity is invisible
        if (!minecraft.options.entityShadows().get() || state.isInvisible) {
            state.shadowRadius = 0.0f;
            ci.cancel();
            return;
        }

        float radius = Math.min(this.getShadowRadius(state), 32.0f);
        state.shadowRadius = radius;
        if (radius <= 0.0f) {
            ci.cancel();
            return;
        }

        double distSq = state.distanceToCameraSq;
        if (distSq >= 256.0) {
            ci.cancel();
            return;
        }
        float strength = (float) ((1.0 - distSq / 256.0) * this.getShadowStrength(state));
        if (strength <= 0.0f) {
            ci.cancel();
            return;
        }
        int minX = Mth.floor(state.x - radius);
        int maxX = Mth.floor(state.x + radius);
        int minZ = Mth.floor(state.z - radius);
        int maxZ = Mth.floor(state.z + radius);
        float maxDrop = Math.min(strength / 0.5f - 1.0f, radius);
        int minY = Mth.floor(state.y - maxDrop);
        int maxY = Mth.floor(state.y);

        BlockPos.MutableBlockPos pos = LUDICROUS_SHADOW_POS.get();
        int lastChunkX = Integer.MIN_VALUE;
        int lastChunkZ = Integer.MIN_VALUE;
        ChunkAccess cachedChunk = null;

        for (int z = minZ; z <= maxZ; z++) {
            int cz = z >> 4;
            for (int x = minX; x <= maxX; x++) {
                int cx = x >> 4;
                if (cx != lastChunkX || cz != lastChunkZ) {
                    pos.set(x, 0, z);
                    cachedChunk = level.getChunk(pos);
                    lastChunkX = cx;
                    lastChunkZ = cz;
                }
                for (int y = minY; y <= maxY; y++) {
                    pos.set(x, y, z);
                    this.extractShadowPiece(state, level, strength, pos, cachedChunk);
                }
            }
        }
        ci.cancel();
    }
}
