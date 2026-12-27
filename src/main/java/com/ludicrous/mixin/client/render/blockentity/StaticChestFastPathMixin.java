package com.ludicrous.mixin.client.render.blockentity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.StaticBlockEntityCache;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.MultiblockChestResources;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Safe static unopened-chest fast path inside {@link ChestRenderer#submit}.
 * Eliminates per-frame cubic lid easing math and Float boxing for closed chests while falling back
 * immediately to vanilla whenever a chest is opening, closing, or animated.
 */
@Mixin(ChestRenderer.class)
public abstract class StaticChestFastPathMixin {
    @Shadow
    @Final
    private SpriteGetter sprites;

    @Shadow
    @Final
    private MultiblockChestResources<ChestModel> models;

    @Shadow
    private static com.mojang.math.Transformation modelTransformation(net.minecraft.core.Direction direction) {
        throw new AssertionError();
    }

    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/blockentity/state/ChestRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$fastPathClosedChest(
        ChestRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.render.staticBlockEntityFastPath) {
            return;
        }
        // Only fast-path completely closed, undamaged chests; opening/closing/breaking chests fall through to vanilla
        if (state == null || state.open != 0.0f || state.breakProgress != null) {
            return;
        }

        poseStack.pushPose();
        poseStack.mulPose(modelTransformation(state.facing));

        SpriteId spriteId = Sheets.chooseSprite(state.material, state.type);
        ChestModel model = this.models.select(state.type);
        //? if >=26.3 {
        /*collector.submitModel(
            model,
            StaticBlockEntityCache.CLOSED_CHEST_OPENNESS,
            poseStack,
            state.lightCoords,
            OverlayTexture.NO_OVERLAY,
            -1,
            spriteId,
            this.sprites,
            0
        );*/
        //?} else {
        collector.submitModel(
            model,
            StaticBlockEntityCache.CLOSED_CHEST_OPENNESS,
            poseStack,
            state.lightCoords,
            OverlayTexture.NO_OVERLAY,
            -1,
            spriteId,
            this.sprites,
            0,
            null
        );
        //?}
        poseStack.popPose();
        LudicrousBootstrap.metrics().recordStaticBlockEntityFastPath();
        ci.cancel();
    }
}
