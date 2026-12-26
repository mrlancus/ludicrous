package com.ludicrous.mixin.client.render.blockentity;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.render.StaticBlockEntityCache;
import com.ludicrous.config.LudicrousConfig;
import net.minecraft.client.renderer.blockentity.SkullBlockRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Caches resolved {@link RenderType} lookups for decorative mob & player skulls in
 * {@link SkullBlockRenderer}. Auto-yields if Enhanced/Better Block Entities is installed.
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
        if (!cfg.general.masterEnabled || !cfg.render.staticBlockEntityFastPath || type == null || skullEntity == null) {
            return;
        }
        // Only fast-path standard non-player skulls directly without bypassing PlayerSkinRenderCache;
        // player skulls use short-TTL cache keyed by ResolvableProfile.
        if (type != SkullBlock.Types.PLAYER) {
            RenderType cached = StaticBlockEntityCache.getOrResolveSkullRenderType(
                type,
                null,
                () -> getSkullRenderType(type, null)
            );
            if (cached != null) {
                LudicrousBootstrap.metrics().recordStaticBlockEntityFastPath();
                cir.setReturnValue(cached);
            }
            return;
        }
        ResolvableProfile profile = skullEntity.getOwnerProfile();
        if (profile == null) {
            RenderType cached = StaticBlockEntityCache.getOrResolveSkullRenderType(
                type,
                null,
                () -> getSkullRenderType(type, null)
            );
            if (cached != null) {
                LudicrousBootstrap.metrics().recordStaticBlockEntityFastPath();
                cir.setReturnValue(cached);
            }
        }
    }
}
