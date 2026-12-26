package com.ludicrous.client.tick;

import org.joml.Vector3fc;

/**
 * Allocation-free dirty-flag state cache for Minecraft 26.2's {@code Lightmap} GPU pass.
 * Compares all 10 shader uniform inputs against the last rendered lightmap state using a tight
 * sub-8-bit epsilon ({@code 1e-4f}) so imperceptible sub-pixel drift skips redundant UBO uploads
 * and GPU render passes while gamma, night vision, darkness, dusk/dawn, and dimension changes
 * invalidate immediately with zero visual difference.
 */
public final class LightmapCacheState {
    /**
     * Smaller than 1 / (255 * 35), well below a single RGBA8_UNORM quantization step.
     */
    public static final float EPSILON = 1.0e-4f;

    private boolean hasRendered;
    private float blockFactor;
    private float skyFactor;
    private float brightness;
    private float darknessEffectScale;
    private float nightVisionEffectIntensity;
    private float bossOverlayWorldDarkening;

    private float blockLightTintX, blockLightTintY, blockLightTintZ;
    private float skyLightColorX, skyLightColorY, skyLightColorZ;
    private float ambientColorX, ambientColorY, ambientColorZ;
    private float nightVisionColorX, nightVisionColorY, nightVisionColorZ;

    /**
     * Returns {@code true} if the lightmap texture already contains an identical result for the
     * supplied inputs and the GPU render pass can be skipped. Otherwise updates the cached snapshot
     * and returns {@code false}.
     */
    public boolean shouldSkipRender(
        float blockFactor,
        float skyFactor,
        float brightness,
        float darknessEffectScale,
        float nightVisionEffectIntensity,
        float bossOverlayWorldDarkening,
        Vector3fc blockLightTint,
        Vector3fc skyLightColor,
        Vector3fc ambientColor,
        Vector3fc nightVisionColor
    ) {
        if (blockLightTint == null || skyLightColor == null || ambientColor == null || nightVisionColor == null) {
            invalidate();
            return false;
        }

        if (hasRendered
            && nearlyEqual(this.blockFactor, blockFactor)
            && nearlyEqual(this.skyFactor, skyFactor)
            && nearlyEqual(this.brightness, brightness)
            && nearlyEqual(this.darknessEffectScale, darknessEffectScale)
            && nearlyEqual(this.nightVisionEffectIntensity, nightVisionEffectIntensity)
            && nearlyEqual(this.bossOverlayWorldDarkening, bossOverlayWorldDarkening)
            && nearlyEqualVec(this.blockLightTintX, this.blockLightTintY, this.blockLightTintZ, blockLightTint)
            && nearlyEqualVec(this.skyLightColorX, this.skyLightColorY, this.skyLightColorZ, skyLightColor)
            && nearlyEqualVec(this.ambientColorX, this.ambientColorY, this.ambientColorZ, ambientColor)
            && nearlyEqualVec(this.nightVisionColorX, this.nightVisionColorY, this.nightVisionColorZ, nightVisionColor)) {
            return true;
        }

        this.blockFactor = blockFactor;
        this.skyFactor = skyFactor;
        this.brightness = brightness;
        this.darknessEffectScale = darknessEffectScale;
        this.nightVisionEffectIntensity = nightVisionEffectIntensity;
        this.bossOverlayWorldDarkening = bossOverlayWorldDarkening;

        this.blockLightTintX = blockLightTint.x();
        this.blockLightTintY = blockLightTint.y();
        this.blockLightTintZ = blockLightTint.z();

        this.skyLightColorX = skyLightColor.x();
        this.skyLightColorY = skyLightColor.y();
        this.skyLightColorZ = skyLightColor.z();

        this.ambientColorX = ambientColor.x();
        this.ambientColorY = ambientColor.y();
        this.ambientColorZ = ambientColor.z();

        this.nightVisionColorX = nightVisionColor.x();
        this.nightVisionColorY = nightVisionColor.y();
        this.nightVisionColorZ = nightVisionColor.z();

        this.hasRendered = true;
        return false;
    }

    public void invalidate() {
        this.hasRendered = false;
    }

    public boolean hasRendered() {
        return hasRendered;
    }

    private static boolean nearlyEqual(float a, float b) {
        if (Float.isNaN(a) || Float.isNaN(b)) {
            return false;
        }
        return Math.abs(a - b) <= EPSILON;
    }

    private static boolean nearlyEqualVec(float ax, float ay, float az, Vector3fc b) {
        return nearlyEqual(ax, b.x()) && nearlyEqual(ay, b.y()) && nearlyEqual(az, b.z());
    }
}
