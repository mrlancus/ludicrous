package com.ludicrous.mixin.client.hypixel.armorstand;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.compat.IrisBridge;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.object.armorstand.ArmorStandArmorModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmorStandRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hypixel Skyblock / crowded-hub fast path for invisible empty marker armor stands used purely
 * as floating hologram nametag anchors.
 *
 * <p>Accelerates BOTH phases of the entity pipeline:
 * <ol>
 *   <li>{@code extractRenderState}: skips {@code HumanoidMobRenderer.extractHumanoidRenderState}
 *       and 10 {@code SynchedEntityData} pose/flag lookups for empty invisible hologram stands
 *       while clearing reused render-state equipment slots cleanly.</li>
 *   <li>{@code submit}: skips full humanoid limb/pose matrix setup and armor layer dispatch
 *       while preserving custom player heads (Fairy Souls, dungeon skulls, minion heads, custom
 *       furniture), held items, spectator visibility, and floating nametag rendering identically
 *       to vanilla (and skips nametag submission during Iris shadow passes).</li>
 * </ol>
 */
@Mixin(ArmorStandRenderer.class)
public abstract class ArmorStandFastPathMixin
    extends LivingEntityRenderer<ArmorStand, ArmorStandRenderState, ArmorStandArmorModel> {

    protected ArmorStandFastPathMixin(EntityRendererProvider.Context context, ArmorStandArmorModel model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(
        method = "extractRenderState(Lnet/minecraft/world/entity/decoration/ArmorStand;Lnet/minecraft/client/renderer/entity/state/ArmorStandRenderState;F)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/HumanoidMobRenderer;extractHumanoidRenderState(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FLnet/minecraft/client/renderer/item/ItemModelResolver;)V"
        ),
        cancellable = true
    )
    private void ludicrous$fastExtractInvisibleHologramStand(
        ArmorStand entity,
        ArmorStandRenderState state,
        float partialTick,
        CallbackInfo ci
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!LudicrousBootstrap.isMasterEnabled() || !cfg.hypixel.armorStandHologramFastPath || entity == null || state == null) {
            return;
        }
        if (this.layers.size() > 4) {
            return;
        }
        if (!state.isInvisible || !state.isInvisibleToPlayer || state.appearsGlowing() || state.displayFireAnimation) {
            return;
        }
        if (state.leashStates != null && !state.leashStates.isEmpty()) {
            return;
        }
        if (!entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.FEET).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()
            || !entity.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty()) {
            return;
        }

        // Clear recycled render-state equipment fields so no stale item ever leaks across frames
        state.headEquipment = ItemStack.EMPTY;
        state.chestEquipment = ItemStack.EMPTY;
        state.legsEquipment = ItemStack.EMPTY;
        state.feetEquipment = ItemStack.EMPTY;
        state.rightHandItemStack = ItemStack.EMPTY;
        state.leftHandItemStack = ItemStack.EMPTY;
        state.rightHandItemState.clear();
        state.leftHandItemState.clear();
        state.wornHeadType = null;
        state.wornHeadProfile = null;
        state.headItem.clear();
        ci.cancel();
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

        if (IrisBridge.isShadowPassActive()) {
            LudicrousBootstrap.metrics().recordShadowPassCulledEntity();
            ci.cancel();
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
