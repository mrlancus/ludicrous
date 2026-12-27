package com.ludicrous.mixin.client.render.entity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eliminates {@code new Quaternionf().rotationZYX(...)} heap allocation on every rotated
 * {@link ModelPart} limb/body/chest/skull every frame and skips identity zero translations.
 */
@Mixin(ModelPart.class)
public final class ModelPartFastRenderMixin {
    @Unique
    private static final Quaternionf LUDICROUS_ROT_SCRATCH = new Quaternionf();

    @Shadow
    public float x;
    @Shadow
    public float y;
    @Shadow
    public float z;
    @Shadow
    public float xRot;
    @Shadow
    public float yRot;
    @Shadow
    public float zRot;
    @Shadow
    public float xScale;
    @Shadow
    public float yScale;
    @Shadow
    public float zScale;

    @Inject(method = "translateAndRotate", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocTranslateAndRotate(PoseStack poseStack, CallbackInfo ci) {
        if (!LudicrousBootstrap.entityShadowFastPathActive) {
            return;
        }
        if (this.x != 0.0F || this.y != 0.0F || this.z != 0.0F) {
            poseStack.translate(this.x / 16.0F, this.y / 16.0F, this.z / 16.0F);
        }
        if (this.xRot != 0.0F || this.yRot != 0.0F || this.zRot != 0.0F) {
            Quaternionf scratch = RenderSystem.isOnRenderThread() ? LUDICROUS_ROT_SCRATCH : new Quaternionf();
            //? if >=26.3 {
            /*poseStack.rotate(scratch.rotationZYX(this.zRot, this.yRot, this.xRot));*/
            //?} else {
            poseStack.mulPose(scratch.rotationZYX(this.zRot, this.yRot, this.xRot));
            //?}
        }
        if (this.xScale != 1.0F || this.yScale != 1.0F || this.zScale != 1.0F) {
            poseStack.scale(this.xScale, this.yScale, this.zScale);
        }
        ci.cancel();
    }
}
