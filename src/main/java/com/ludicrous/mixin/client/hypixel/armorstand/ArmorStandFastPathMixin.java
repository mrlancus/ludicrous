package com.ludicrous.mixin.client.hypixel.armorstand;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.object.armorstand.ArmorStandArmorModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hypixel Skyblock / crowded-hub fast path for invisible empty marker armor stands used purely
 * as floating hologram nametag anchors. Skips full humanoid model setup, rotations, and armor/layer
 * dispatch while preserving custom player heads (Fairy Souls, dungeon skulls, minion heads, custom
 * furniture), held items, spectator visibility, and floating nametag rendering identically to vanilla.
 */
@Mixin(ArmorStandRenderer.class)
public abstract class ArmorStandFastPathMixin
    extends LivingEntityRenderer<ArmorStand, ArmorStandRenderState, ArmorStandArmorModel> {

    protected ArmorStandFastPathMixin(EntityRendererProvider.Context context, ArmorStandArmorModel model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(
        method = "submit(Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void ludicrous$fastPathInvisibleHologramStand(
        ArmorStandRenderState state,
        PoseStack poseStack,
        SubmitNodeCollector collector,
        CameraRenderState cameraState,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.hypixel.armorStandHologramFastPath || state == null) {
            return;
        }
        // Vanilla ArmorStandRenderer registers exactly 4 layers; bail out if a mod added custom layers
        if (this.layers.size() > 4) {
            return;
        }
        if (!ludicrous$isPureInvisibleHologram(state)) {
            return;
        }

        if (state.nameTag != null || state.scoreText != null) {
            this.submitNameDisplay(state, poseStack, collector, cameraState);
            LudicrousBootstrap.metrics().recordArmorStandFastPath();
        } else {
            LudicrousBootstrap.metrics().recordCulledEntity();
        }
        ci.cancel();
    }

    @Unique
    private static boolean ludicrous$isPureInvisibleHologram(ArmorStandRenderState state) {
        // Must be invisible to the local viewer (preserves Spectator & friendly-invisible translucency, Audit C2)
        if (!state.isInvisible || !state.isInvisibleToPlayer || state.appearsGlowing() || state.displayFireAnimation) {
            return false;
        }
        if (state.leashStates != null && !state.leashStates.isEmpty()) {
            return false;
        }
        // Preserve custom skulls, Fairy Souls, dungeon secrets, minion/NPC heads, and head-slot blocks (Audit C2)
        if (state.wornHeadType != null || state.wornHeadProfile != null || !state.headItem.isEmpty()) {
            return false;
        }
        return state.headEquipment.isEmpty()
            && state.chestEquipment.isEmpty()
            && state.legsEquipment.isEmpty()
            && state.feetEquipment.isEmpty()
            && state.rightHandItemStack.isEmpty()
            && state.leftHandItemStack.isEmpty()
            && state.rightHandItemState.isEmpty()
            && state.leftHandItemState.isEmpty();
    }
}
