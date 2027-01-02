package com.ludicrous.client.compat;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-dependency, ultra-low-overhead runtime bridge to Iris Shaders.
 *
 * <p>Never directly references {@code net.irisshaders.iris.*} types so Ludicrous runs cleanly on
 * profiles without Iris (such as Hypixel Skyblock 26.2). When Iris is present, resolves a direct
 * {@link MethodHandle} to {@code ShadowRenderer.ACTIVE} (falling back to
 * {@code ShadowRenderingState.areShadowsCurrentlyBeingRendered()}) for sub-nanosecond,
 * zero-allocation shadow-pass detection.
 */
public final class IrisBridge {
    private static final String SHADOW_RENDERER_CLASS = "net.irisshaders.iris.shadows.ShadowRenderer";
    private static final String SHADOW_STATE_CLASS = "net.irisshaders.iris.shadows.ShadowRenderingState";
    private static final String IRIS_CLASS = "net.irisshaders.iris.Iris";

    private static final AtomicBoolean RESOLVED = new AtomicBoolean(false);
    private static volatile boolean irisAvailable;
    private static volatile MethodHandle shadowActiveGetter;
    private static volatile MethodHandle currentPackNameGetter;

    // Test override hook (null during real gameplay)
    private static volatile Boolean testShadowPassOverride;

    private IrisBridge() {
    }

    /**
     * Fast check: returns {@code true} only when Iris is loaded AND actively rendering a shadow pass.
     */
    public static boolean isShadowPassActive() {
        Boolean override = testShadowPassOverride;
        if (override != null) {
            return override;
        }
        if (!RESOLVED.get()) {
            resolveOnce();
        }
        MethodHandle getter = shadowActiveGetter;
        if (getter == null) {
            return false;
        }
        try {
            return (boolean) getter.invokeExact();
        } catch (Throwable t) {
            // Never crash rendering if an unexpected Iris version changes signatures
            shadowActiveGetter = null;
            LudicrousConstants.LOGGER.warn("Disabled Iris shadow-pass bridge due to unexpected error: {}", t.toString());
            return false;
        }
    }

    public static boolean isIrisLoaded() {
        if (!RESOLVED.get()) {
            resolveOnce();
        }
        return irisAvailable;
    }

    /**
     * Best-effort lookup of the currently selected Iris shader pack name for diagnostics/UI.
     */
    public static String activeShaderPackName() {
        if (!RESOLVED.get()) {
            resolveOnce();
        }
        MethodHandle getter = currentPackNameGetter;
        if (getter == null) {
            return "";
        }
        try {
            Object raw = getter.invoke();
            return raw instanceof String s ? s : "";
        } catch (Throwable ignored) {
            return "";
        }
    }

    /**
     * Package/test helper to simulate Iris shadow pass state in headless JUnit tests.
     */
    public static void setTestShadowPassOverride(Boolean override) {
        testShadowPassOverride = override;
    }

    private static void resolveOnce() {
        if (!RESOLVED.compareAndSet(false, true)) {
            return;
        }
        if (!LudicrousBootstrap.compatReport().isIrisLoaded()) {
            irisAvailable = false;
            return;
        }
        irisAvailable = true;
        MethodHandles.Lookup lookup = MethodHandles.publicLookup();

        // Preferred fast path: direct static boolean field getter on ShadowRenderer.ACTIVE
        try {
            Class<?> shadowRendererClass = Class.forName(SHADOW_RENDERER_CLASS, false, IrisBridge.class.getClassLoader());
            Field activeField = shadowRendererClass.getField("ACTIVE");
            shadowActiveGetter = lookup.unreflectGetter(activeField);
        } catch (Throwable primaryFailure) {
            // Fallback: public static boolean ShadowRenderingState.areShadowsCurrentlyBeingRendered()
            try {
                Class<?> shadowStateClass = Class.forName(SHADOW_STATE_CLASS, false, IrisBridge.class.getClassLoader());
                shadowActiveGetter = lookup.findStatic(
                    shadowStateClass,
                    "areShadowsCurrentlyBeingRendered",
                    MethodType.methodType(boolean.class)
                );
            } catch (Throwable secondaryFailure) {
                LudicrousConstants.LOGGER.info(
                    "Iris detected, but shadow-pass state hook was unavailable ({}); Iris shadow culling will stay passive.",
                    secondaryFailure.getClass().getSimpleName()
                );
            }
        }

        // Optional diagnostics helper: Iris.getCurrentPackName()
        try {
            Class<?> irisClass = Class.forName(IRIS_CLASS, false, IrisBridge.class.getClassLoader());
            currentPackNameGetter = lookup.findStatic(
                irisClass,
                "getCurrentPackName",
                MethodType.methodType(String.class)
            );
        } catch (Throwable ignored) {
            currentPackNameGetter = null;
        }
    }
}
