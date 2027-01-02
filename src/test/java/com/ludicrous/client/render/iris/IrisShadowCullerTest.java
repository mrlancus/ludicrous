package com.ludicrous.client.render.iris;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IrisShadowCullerTest {
    @Test
    void neverCullsLightEmittingBlockEntitiesForPhotonLpvSafety() {
        // Even 200 blocks away, glowing block entities (lightEmission > 0) MUST NEVER be culled in shadow pass
        assertFalse(IrisShadowCuller.shouldCullBlockEntityShadow(200.0 * 200.0, 15, true, false, false, 64));
        assertFalse(IrisShadowCuller.shouldCullBlockEntityShadow(200.0 * 200.0, 1, false, true, false, 64));
        assertFalse(IrisShadowCuller.shouldCullBlockEntityShadow(200.0 * 200.0, 7, false, false, true, 64));
    }

    @Test
    void appliesTieredDistancesForSignsSmallDecorAndStorageBlockEntities() {
        // Signs cull beyond 24 blocks
        assertFalse(IrisShadowCuller.shouldCullBlockEntityShadow(20.0 * 20.0, 0, true, false, false, 64));
        assertTrue(IrisShadowCuller.shouldCullBlockEntityShadow(25.0 * 25.0, 0, true, false, false, 64));

        // Skulls / enchanting tables cull beyond 36 blocks
        assertFalse(IrisShadowCuller.shouldCullBlockEntityShadow(35.0 * 35.0, 0, false, true, false, 64));
        assertTrue(IrisShadowCuller.shouldCullBlockEntityShadow(37.0 * 37.0, 0, false, true, false, 64));

        // Chests / banners / shulker boxes cull beyond configured limit (64)
        assertFalse(IrisShadowCuller.shouldCullBlockEntityShadow(60.0 * 60.0, 0, false, false, true, 64));
        assertTrue(IrisShadowCuller.shouldCullBlockEntityShadow(65.0 * 65.0, 0, false, false, true, 64));
    }

    @Test
    void cullsSubPixelTinyEntitiesOnlyBeyondConfiguredThreshold() {
        assertFalse(IrisShadowCuller.shouldCullTinyEntityAtDistanceSq(20.0 * 20.0, 32));
        assertFalse(IrisShadowCuller.shouldCullTinyEntityAtDistanceSq(32.0 * 32.0, 32));
        assertTrue(IrisShadowCuller.shouldCullTinyEntityAtDistanceSq(33.0 * 33.0, 32));

        // Enforces minimum safe floor of 16 blocks even if given a tiny threshold
        assertFalse(IrisShadowCuller.shouldCullTinyEntityAtDistanceSq(15.0 * 15.0, 4));
        assertTrue(IrisShadowCuller.shouldCullTinyEntityAtDistanceSq(17.0 * 17.0, 4));
    }
}
