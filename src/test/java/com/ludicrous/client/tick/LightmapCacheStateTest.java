package com.ludicrous.client.tick;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LightmapCacheStateTest {
    @Test
    void skipsRedundantRendersWithinSubQuantizationEpsilon() {
        LightmapCacheState cache = new LightmapCacheState();
        Vector3f white = new Vector3f(1f, 1f, 1f);
        Vector3f sky = new Vector3f(0.95f, 0.96f, 1.0f);
        Vector3f ambient = new Vector3f(0.1f, 0.1f, 0.12f);
        Vector3f nv = new Vector3f(0.2f, 0.8f, 0.2f);

        // First render must always execute
        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 0.5f, 0.0f, 0.0f, 0.0f, white, sky, ambient, nv));
        assertTrue(cache.hasRendered());

        // Identical inputs skip GPU pass
        assertTrue(cache.shouldSkipRender(1.4f, 1.0f, 0.5f, 0.0f, 0.0f, 0.0f, white, sky, ambient, nv));

        // Imperceptible sub-8-bit flicker drift (< 1e-4) skips GPU pass
        assertTrue(cache.shouldSkipRender(1.40005f, 1.0f, 0.5f, 0.0f, 0.0f, 0.0f, white, sky, ambient, nv));
    }

    @Test
    void invalidatesImmediatelyOnGammaNightVisionDarknessOrDimensionChange() {
        LightmapCacheState cache = new LightmapCacheState();
        Vector3f blockTint = new Vector3f(1.0f, 0.9f, 0.8f);
        Vector3f sky = new Vector3f(1.0f, 1.0f, 1.0f);
        Vector3f ambient = new Vector3f(0.1f, 0.1f, 0.1f);
        Vector3f nv = new Vector3f(0.0f, 1.0f, 0.0f);

        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 0.5f, 0.0f, 0.0f, 0.0f, blockTint, sky, ambient, nv));

        // Gamma / brightness change
        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 1.0f, 0.0f, 0.0f, 0.0f, blockTint, sky, ambient, nv));

        // Night vision potion activates
        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 1.0f, 0.0f, 0.85f, 0.0f, blockTint, sky, ambient, nv));

        // Warden darkness pulse
        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 1.0f, 0.4f, 0.85f, 0.0f, blockTint, sky, ambient, nv));

        // Dimension swap (Nether/End ambient tint)
        Vector3f netherAmbient = new Vector3f(0.3f, 0.08f, 0.05f);
        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 1.0f, 0.4f, 0.85f, 0.0f, blockTint, sky, netherAmbient, nv));

        // After close/invalidation, next render must run
        cache.invalidate();
        assertFalse(cache.hasRendered());
        assertFalse(cache.shouldSkipRender(1.4f, 1.0f, 1.0f, 0.4f, 0.85f, 0.0f, blockTint, sky, netherAmbient, nv));
    }
}
