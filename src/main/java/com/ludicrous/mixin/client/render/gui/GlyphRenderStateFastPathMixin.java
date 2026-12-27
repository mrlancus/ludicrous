package com.ludicrous.mixin.client.render.gui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.LudicrousClient;
import com.ludicrous.client.render.GlyphTextureSetupCache;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GlyphRenderState;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Eliminates the 64-byte {@code new Matrix4f()} AND {@code new TextureSetup(...)} record allocated
 * for EVERY SINGLE GUI CHARACTER rendered every frame inside {@link GlyphRenderState}.
 *
 * <p>Also makes {@code GuiRenderer#addElementToMesh}'s {@code textureSetup.equals(previousTextureSetup)}
 * succeed by single-cycle reference identity ({@code ==}) across consecutive glyphs. 100% Blaze3D-safe.
 */
@Mixin(GlyphRenderState.class)
public final class GlyphRenderStateFastPathMixin {
    static {
        LudicrousClient.registerFontCacheClearHook(GlyphTextureSetupCache::clear);
        LudicrousClient.registerWorldCacheClearHook(GlyphTextureSetupCache::clear);
    }

    @Shadow
    @Final
    private Matrix3x2fc pose;

    @Shadow
    @Final
    private TextRenderable renderable;

    @Inject(method = "buildVertices", at = @At("HEAD"), cancellable = true)
    private void ludicrous$zeroAllocGlyphVertices(VertexConsumer vertexConsumer, CallbackInfo ci) {
        if (!LudicrousBootstrap.guiTextCacheActive) {
            return;
        }
        Matrix4f scratch = RenderSystem.isOnRenderThread() ? GlyphTextureSetupCache.SCRATCH_MATRIX : new Matrix4f();
        scratch.identity().mul(this.pose);
        this.renderable.render(scratch, vertexConsumer, 15728880, true);
        ci.cancel();
    }

    @Inject(method = "textureSetup", at = @At("HEAD"), cancellable = true)
    private void ludicrous$cachedGlyphTextureSetup(CallbackInfoReturnable<TextureSetup> cir) {
        if (!LudicrousBootstrap.guiTextCacheActive) {
            return;
        }
        cir.setReturnValue(GlyphTextureSetupCache.getOrCreateGlyphTextureSetup(this.renderable.textureView()));
    }
}
