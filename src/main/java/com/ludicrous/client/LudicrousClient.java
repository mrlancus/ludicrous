package com.ludicrous.client;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;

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
            "Ludicrous client ready | Preset: {} -> {} | Backend: {} ({})",
            LudicrousBootstrap.config().general.preset.displayName(),
            LudicrousBootstrap.effectivePreset().displayName(),
            LudicrousBootstrap.hardwareProfile().graphicsBackend(),
            LudicrousBootstrap.hardwareProfile().gpuName()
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
}
