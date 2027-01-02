package com.ludicrous.mixin.client.render.iris.reversedz;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.iris.IrisReversedZNormalizer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Soft-dependency mixin targeting Iris's {@code CapturedRenderingState#setGbufferProjection(Matrix4f)}.
 *
 * <p>Only applied by {@code LudicrousMixinPlugin} when Iris is installed and the target class is
 * present on the classpath. If an unpatched 26.2 Iris build passes a raw reversed-Z projection matrix
 * (IrisShaders/Iris#3241), this normalizes it in-place to standard OpenGL {@code [-1, 1]} forward-Z
 * so {@code BaseClippingPlanes} and {@code AdvancedShadowCullingFrustum} cull shadow sections
 * accurately (~92% fewer redundant shadow sections). On patched Iris builds where
 * {@code MatrixUtils.undoRevZ} already ran, {@link IrisReversedZNormalizer#normalizeInPlaceIfReversedZ}
 * is a strict no-op (zero double-inversion).
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CapturedRenderingState", remap = false)
public final class IrisReversedZShadowFixMixin {
    @Inject(method = "setGbufferProjection(Lorg/joml/Matrix4f;)V", at = @At("HEAD"), remap = false, require = 0)
    private void ludicrous$normalizeReversedZProjection(Matrix4f gbufferProjection, CallbackInfo ci) {
        if (!LudicrousBootstrap.irisReversedZShadowFixActive || gbufferProjection == null) {
            return;
        }
        if (IrisReversedZNormalizer.normalizeInPlaceIfReversedZ(gbufferProjection)) {
            LudicrousBootstrap.metrics().recordReversedZShadowFix();
        }
    }
}
