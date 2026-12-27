package com.ludicrous.client.render;

import com.ludicrous.bootstrap.LudicrousBootstrap;
//? if >=26.3 {
/*import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;*/
//?} else {
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
//?}
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix4f;

/**
 * Render-thread scratch {@link Matrix4f} and 2-slot identity cache for GUI glyph {@link TextureSetup}s.
 *
 * <p>Eliminates a 64-byte {@code new Matrix4f()} and a {@code new TextureSetup(...)} record
 * allocation on EVERY SINGLE GUI CHARACTER rendered every frame, and makes
 * {@code GuiRenderer#addElementToMesh}'s {@code textureSetup.equals(previousTextureSetup)}
 * succeed by fast reference identity ({@code ==}) across consecutive glyphs.
 */
public final class GlyphTextureSetupCache {
    public static final Matrix4f SCRATCH_MATRIX = new Matrix4f();

    private static GpuTextureView cachedTex0;
    private static GpuTextureView cachedLm0;
    private static GpuSampler cachedSampler0;
    private static TextureSetup cachedSetup0;

    private static GpuTextureView cachedTex1;
    private static GpuTextureView cachedLm1;
    private static GpuSampler cachedSampler1;
    private static TextureSetup cachedSetup1;

    private static int cachedEpoch = -1;

    private GlyphTextureSetupCache() {
    }

    public static TextureSetup getOrCreateGlyphTextureSetup(GpuTextureView textureView) {
        int epoch = LudicrousBootstrap.fontReloadEpoch();
        if (epoch != cachedEpoch) {
            clear();
            cachedEpoch = epoch;
        }
        GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        Minecraft mc = Minecraft.getInstance();
        GpuTextureView lightmap = (mc != null && mc.gameRenderer != null) ? mc.gameRenderer.lightmap() : null;

        if (cachedSetup0 != null && cachedTex0 == textureView && cachedLm0 == lightmap && cachedSampler0 == sampler) {
            return cachedSetup0;
        }
        if (cachedSetup1 != null && cachedTex1 == textureView && cachedLm1 == lightmap && cachedSampler1 == sampler) {
            return cachedSetup1;
        }

        TextureSetup fresh = TextureSetup.singleTextureWithLightmap(textureView, sampler);
        // Shift slot 0 -> slot 1, insert new in slot 0 (MRU 2-way cache)
        cachedTex1 = cachedTex0;
        cachedLm1 = cachedLm0;
        cachedSampler1 = cachedSampler0;
        cachedSetup1 = cachedSetup0;

        cachedTex0 = textureView;
        cachedLm0 = lightmap;
        cachedSampler0 = sampler;
        cachedSetup0 = fresh;
        return fresh;
    }

    public static void clear() {
        cachedTex0 = null;
        cachedLm0 = null;
        cachedSampler0 = null;
        cachedSetup0 = null;
        cachedTex1 = null;
        cachedLm1 = null;
        cachedSampler1 = null;
        cachedSetup1 = null;
        cachedEpoch = -1;
    }
}
