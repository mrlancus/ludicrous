package com.ludicrous.mixin.client.render.iris.photon;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.iris.PhotonShaderPatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Soft-dependency mixin targeting Iris's {@code JcppProcessor#glslPreprocessSource} at shader-load time.
 *
 * <p>Only applied by {@code LudicrousMixinPlugin} when Iris is installed and {@code JcppProcessor}
 * exists on the classpath. Zero per-frame CPU cost: runs once per shader program during pack load
 * or shader reload, never touches non-Photon packs, and bundles zero Photon code.
 */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.preprocessor.JcppProcessor", remap = false)
public final class IrisPhotonPreprocessorMixin {
    @Inject(
        method = "glslPreprocessSource(Ljava/lang/String;Ljava/lang/Iterable;)Ljava/lang/String;",
        at = @At("RETURN"),
        cancellable = true,
        remap = false,
        require = 0
    )
    private static void ludicrous$optimizePhotonGlsl(
        String source,
        Iterable<?> environmentDefines,
        CallbackInfoReturnable<String> cir
    ) {
        if (!LudicrousBootstrap.photonShaderOptimizerActive) {
            return;
        }
        String preprocessed = cir.getReturnValue();
        if (preprocessed == null || preprocessed.isEmpty()) {
            return;
        }
        boolean turboMode = LudicrousBootstrap.config().render.photonTurboMode;
        PhotonShaderPatcher.PatchResult result = PhotonShaderPatcher.optimize(preprocessed, turboMode);
        if (result.modified()) {
            LudicrousBootstrap.metrics().recordPhotonPatchedShader();
            if (LudicrousBootstrap.config().general.verboseStartupLog) {
                LudicrousConstants.LOGGER.info(
                    "Optimized Photon GLSL shader program ({})",
                    String.join(", ", result.appliedPatches())
                );
            }
            cir.setReturnValue(result.source());
        }
    }
}
