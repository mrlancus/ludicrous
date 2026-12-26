package com.ludicrous.mixin.client.render.blockentity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.StaticBlockEntityCache;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zero-allocation enum-indexed {@link RenderType} fast path for standard decorative skulls
 * (and unskinned player skulls) in {@link SkullBlockRenderer} (Audit H10).
 * Auto-yields if Enhanced/Better Block Entities is installed.
 */
@Mixin(SkullBlockRenderer.class)
public abstract class SkullRenderTypeCacheMixin {
    @Shadow
    private static RenderType getSkullRenderType(SkullBlock.Type type, net.minecraft.resources.Identifier skin) {
        throw new AssertionError();
    }

    @Inject(method = "resolveSkullRenderType", at = @At("HEAD"), cancellable = true)
    private void ludicrous$cacheStaticSkullRenderType(
        SkullBlock.Type type,
        SkullBlockEntity skullEntity,
        CallbackInfoReturnable<RenderType> cir
    ) {
        LudicrousConfig cfg = LudicrousBootstrap.config();
        if (!cfg.general.masterEnabled || !cfg.render.staticBlockEntityFastPath) {
            return;
        }
        if (!(type instanceof SkullBlock.Types enumType) || skullEntity == null) {
            return;
        }
        if (enumType == SkullBlock.Types.PLAYER && skullEntity.getOwnerProfile() != null) {
            return;
        }

        RenderType cached = StaticBlockEntityCache.getCachedVanillaSkull(enumType);
        if (cached == null) {
            cached = getSkullRenderType(enumType, null);
            StaticBlockEntityCache.putCachedVanillaSkull(enumType, cached);
        }
        if (cached != null) {
            LudicrousBootstrap.metrics().recordStaticBlockEntityFastPath();
            cir.setReturnValue(cached);
        }
    }
}
