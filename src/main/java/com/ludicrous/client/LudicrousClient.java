package com.ludicrous.client;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import com.ludicrous.config.LudicrousConfig;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Client-only entrypoint. Never referenced from common or dedicated-server code.
 * Strictly Blaze3D-only — zero raw OpenGL calls.
 */
public final class LudicrousClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LudicrousBootstrap.ensureInitialized();
        refreshBlaze3dGraphicsInfo();
        LudicrousConstants.LOGGER.info(
            "Ludicrous client ready | Preset: {} -> {} | Backend: {} ({}) | Live A/B Key: {}",
            LudicrousBootstrap.config().general.preset.displayName(),
            LudicrousBootstrap.effectivePreset().displayName(),
            LudicrousBootstrap.hardwareProfile().graphicsBackend(),
            LudicrousBootstrap.hardwareProfile().gpuName(),
            LudicrousBootstrap.config().general.liveToggleKey.displayName()
        );
    }

    /**
     * Queries Minecraft 26.2's Blaze3D {@link GpuDevice} safely without touching OpenGL directly.
     * Safe to invoke before or after the renderer initializes.
     */
    public static void refreshBlaze3dGraphicsInfo() {
        try {
            GpuDevice device = RenderSystem.tryGetDevice();
            if (device != null) {
                DeviceInfo info = device.getDeviceInfo();
                if (info != null) {
                    String backend = info.backendName();
                    if (info.isZZeroToOne()) {
                        backend = backend + " (Reversed-Z / 0..1)";
                    }
                    String gpu = info.name();
                    if (info.vendorName() != null && !info.vendorName().isBlank() && !gpu.contains(info.vendorName())) {
                        gpu = info.vendorName() + " " + gpu;
                    }
                    LudicrousBootstrap.hardwareProfile().updateClientGraphicsInfo(backend, gpu);
                }
            }
        } catch (Throwable ignored) {
            // Blaze3D device may not be created yet during early mod init; refreshed when config screen opens.
        }
    }

    /**
     * Toggles the Ludicrous Master Switch live in-game without restarting, clears occlusion caches,
     * refreshes chunk visuals for leaf-face culling, and displays a crisp action-bar status message.
     */
    public static void toggleMasterLive() {
        LudicrousConfig updated = LudicrousBootstrap.config().copy();
        updated.general.masterEnabled = !updated.general.masterEnabled;
        LudicrousBootstrap.saveUpdatedConfig(updated);
        AsyncOcclusionManager.clearCaches();
        reloadWorldChunksIfLoaded();

        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.gui != null && mc.gui.hud != null) {
            Component msg = updated.general.masterEnabled
                ? Component.literal("Ludicrous: ON ")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                    .append(Component.literal("[" + LudicrousBootstrap.effectivePreset().displayName() + "]")
                        .withStyle(ChatFormatting.GREEN))
                : Component.literal("Ludicrous: PAUSED ")
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                    .append(Component.literal("(Live A/B Baseline Mode)")
                        .withStyle(ChatFormatting.GRAY));
            mc.gui.hud.setOverlayMessage(msg, false);
        }
    }

    /**
     * Triggers an immediate terrain chunk mesh rebuild when visual settings (Master Switch or
     * Leaf Culling Mode) change so players do not have to manually press F3+A.
     */
    public static void reloadWorldChunksIfLoaded() {
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.level != null && mc.levelExtractor != null) {
            mc.levelExtractor.allChanged();
        }
    }
}
