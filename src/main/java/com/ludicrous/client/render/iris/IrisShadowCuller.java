package com.ludicrous.client.render.iris;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ConduitBlockEntity;
import net.minecraft.world.level.block.entity.EnchantingTableBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HangingSignBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.entity.StructureBlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Shader-safe entity and block-entity culling policy executed strictly during Iris shadow passes.
 *
 * <p>Design guarantees:
 * <ul>
 *   <li>Never culls the local player, player vehicles/passengers, bosses, or glowing/large structures.</li>
 *   <li>Never culls any light-emitting block entity ({@code getLightEmission() > 0}) so Photon's
 *       LPV colored lighting voxelization remains 100% intact.</li>
 *   <li>Skips entities that cast zero shadow geometry (invisible empty armor stands, markers,
 *       text displays, interactions, area effect clouds) and sub-pixel distant tiny entities
 *       (items, XP orbs, arrows, tiny ambient mobs) plus distant low-impact block entities
 *       (signs, skulls, enchanting books, distant chests).</li>
 * </ul>
 */
public final class IrisShadowCuller {
    private static final double MIN_SAFE_ENTITY_SHADOW_DIST_SQ = 16.0 * 16.0;
    private static final double TINY_MOB_SHADOW_DIST_SQ = 48.0 * 48.0;

    private IrisShadowCuller() {
    }

    /**
     * Pure distance/threshold predicate for headless unit testing.
     */
    public static boolean shouldCullTinyEntityAtDistanceSq(double distSq, int configuredTinyEntityDistance) {
        int clamped = Math.max(16, configuredTinyEntityDistance);
        double thresholdSq = (double) clamped * (double) clamped;
        return distSq > thresholdSq;
    }

    /**
     * Pure distance/threshold predicate for block-entity shadow culling (headless testable).
     */
    public static boolean shouldCullBlockEntityShadow(
        double distSq,
        int lightEmission,
        boolean isSign,
        boolean isSmallDecor,
        boolean isStandardStorage,
        int configuredBeShadowDistance
    ) {
        // CRITICAL: Never cull glowing block entities so Photon LPV voxelization stays 100% intact!
        if (lightEmission > 0) {
            return false;
        }
        int limit = Math.max(24, configuredBeShadowDistance);
        if (isSign) {
            double signLimit = Math.min(24.0, limit);
            return distSq > signLimit * signLimit;
        }
        if (isSmallDecor) {
            double smallLimit = Math.min(36.0, limit);
            return distSq > smallLimit * smallLimit;
        }
        if (isStandardStorage) {
            return distSq > (double) limit * (double) limit;
        }
        return false;
    }

    public static boolean shouldCullEntityInShadowPass(Entity entity, double camX, double camY, double camZ) {
        if (!LudicrousBootstrap.irisShadowPassCullingActive || entity == null) {
            return false;
        }
        // Always keep bosses and entities currently being ridden/riding the local player
        if (entity instanceof EnderDragon || entity instanceof WitherBoss) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.player != null) {
            if (entity == mc.player || entity.hasIndirectPassenger(mc.player) || mc.player.getVehicle() == entity) {
                return false;
            }
        }

        // Zero-shadow utility entities (cast zero shadow geometry at ANY distance)
        if (entity instanceof Marker
            || entity instanceof Interaction
            || entity instanceof AreaEffectCloud
            || entity instanceof Display.TextDisplay) {
            return true;
        }

        // Invisible empty marker armor stands (Hypixel holograms, datapack anchors) cast zero shadows
        if (entity instanceof ArmorStand stand && isZeroShadowArmorStand(stand)) {
            return true;
        }

        double dx = entity.getX() - camX;
        double dy = entity.getY() - camY;
        double dz = entity.getZ() - camZ;
        double distSq = dx * dx + dy * dy + dz * dz;

        if (distSq <= MIN_SAFE_ENTITY_SHADOW_DIST_SQ) {
            return false;
        }

        LudicrousConfig cfg = LudicrousBootstrap.config();
        int tinyDist = cfg.render.irisShadowTinyEntityDistance;

        // Sub-pixel distant tiny non-mob entities (items, XP orbs, arrows, projectiles)
        if (entity instanceof ItemEntity
            || entity instanceof ExperienceOrb
            || entity instanceof AbstractArrow
            || entity instanceof ThrowableItemProjectile
            || entity instanceof FishingHook
            || entity instanceof EyeOfEnder
            || entity instanceof FireworkRocketEntity) {
            return shouldCullTinyEntityAtDistanceSq(distSq, tinyDist);
        }

        // Distant tiny ambient mobs (sub-pixel in 2K-4K shadow maps beyond 48 blocks)
        if (entity instanceof Bat
            || entity instanceof Silverfish
            || entity instanceof Endermite
            || entity instanceof Bee) {
            return distSq > Math.max(TINY_MOB_SHADOW_DIST_SQ, (double) tinyDist * (double) tinyDist);
        }

        return false;
    }

    public static boolean shouldCullBlockEntityInShadowPass(BlockEntity blockEntity, Vec3 cameraPos) {
        if (!LudicrousBootstrap.irisShadowPassCullingActive || blockEntity == null || cameraPos == null) {
            return false;
        }
        // Exempt global beams, moving pistons, and large special structures
        if (blockEntity instanceof BeaconBlockEntity
            || blockEntity instanceof ConduitBlockEntity
            || blockEntity instanceof TheEndGatewayBlockEntity
            || blockEntity instanceof StructureBlockEntity
            || blockEntity instanceof PistonMovingBlockEntity) {
            return false;
        }

        int lightEmission = blockEntity.getBlockState().getLightEmission();
        if (lightEmission > 0) {
            return false;
        }

        boolean isSign = blockEntity instanceof SignBlockEntity || blockEntity instanceof HangingSignBlockEntity;
        boolean isSmallDecor = blockEntity instanceof SkullBlockEntity || blockEntity instanceof EnchantingTableBlockEntity;
        boolean isStandardStorage = blockEntity instanceof ChestBlockEntity
            || blockEntity instanceof EnderChestBlockEntity
            || blockEntity instanceof ShulkerBoxBlockEntity
            || blockEntity instanceof BannerBlockEntity;

        if (!isSign && !isSmallDecor && !isStandardStorage) {
            return false;
        }

        BlockPos pos = blockEntity.getBlockPos();
        double dx = (pos.getX() + 0.5) - cameraPos.x;
        double dy = (pos.getY() + 0.5) - cameraPos.y;
        double dz = (pos.getZ() + 0.5) - cameraPos.z;
        double distSq = dx * dx + dy * dy + dz * dz;

        int configuredLimit = LudicrousBootstrap.config().render.irisShadowBlockEntityDistance;
        return shouldCullBlockEntityShadow(distSq, lightEmission, isSign, isSmallDecor, isStandardStorage, configuredLimit);
    }

    private static boolean isZeroShadowArmorStand(ArmorStand stand) {
        if (!stand.isInvisible() || stand.isVehicle() || stand.isPassenger()) {
            return false;
        }
        return stand.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
            && stand.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
            && stand.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
            && stand.getItemBySlot(EquipmentSlot.FEET).isEmpty()
            && stand.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()
            && stand.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty();
    }
}
