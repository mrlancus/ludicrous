package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.SkullBlock;

import java.util.Arrays;

/**
 * Zero-allocation enum-indexed cache for static vanilla skull {@link RenderType}s (Audit H10).
 * Invalidates automatically on resource reload.
 */
public final class StaticBlockEntityCache {
    public static final Float CLOSED_CHEST_OPENNESS = Float.valueOf(0.0f);

    // Zero-allocation fast array for vanilla SkullBlock.Types (skeleton, creeper, zombie, dragon, piglin, default player)
    private static final RenderType[] VANILLA_SKULL_TYPES = new RenderType[SkullBlock.Types.values().length];
    private static int cachedEpoch = -1;

    private StaticBlockEntityCache() {
    }

    /**
     * Zero-allocation lookup for standard non-profile vanilla skulls (Audit H10).
     */
    public static RenderType getCachedVanillaSkull(SkullBlock.Types type) {
        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (epoch != cachedEpoch) {
            Arrays.fill(VANILLA_SKULL_TYPES, null);
            cachedEpoch = epoch;
            return null;
        }
        return VANILLA_SKULL_TYPES[type.ordinal()];
    }

    public static void putCachedVanillaSkull(SkullBlock.Types type, RenderType renderType) {
        if (renderType != null) {
            cachedEpoch = LudicrousBootstrap.fontReloadEpoch();
            VANILLA_SKULL_TYPES[type.ordinal()] = renderType;
        }
    }

    public static void clear() {
        Arrays.fill(VANILLA_SKULL_TYPES, null);
        cachedEpoch = -1;
    }
}
