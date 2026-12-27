package com.ludicrous.client;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.culling.AsyncOcclusionManager;
import com.ludicrous.client.render.StaticBlockEntityCache;
import com.ludicrous.config.LudicrousConfig;
//? if >=26.3 {
/*import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.device.GpuDevice;*/
//?} else {
import com.mojang.blaze3d.systems.DeviceInfo;
import com.mojang.blaze3d.systems.GpuDevice;
//?}
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Client-only entrypoint. Never referenced from common or dedicated-server code.
 * Strictly Blaze3D-only — zero raw OpenGL calls.
 */
public final class LudicrousClient implements ClientModInitializer {
    private static final List<Runnable> FONT_CACHE_CLEAR_HOOKS = new CopyOnWriteArrayList<>();
    private static final List<Runnable> WORLD_CACHE_CLEAR_HOOKS = new CopyOnWriteArrayList<>();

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

    public static void registerFontCacheClearHook(Runnable hook) {
        if (hook != null) {
            FONT_CACHE_CLEAR_HOOKS.add(hook);
        }
    }

    public static void registerWorldCacheClearHook(Runnable hook) {
        if (hook != null) {
            WORLD_CACHE_CLEAR_HOOKS.add(hook);
        }
    }

    public static void clearFontCaches() {
        StaticBlockEntityCache.clear();
        for (Runnable hook : FONT_CACHE_CLEAR_HOOKS) {
            try {
                hook.run();
            } catch (Throwable ignored) {
            }
        }
    }

    public static void clearWorldCaches() {
        AsyncOcclusionManager.clearCaches();
        for (Runnable hook : WORLD_CACHE_CLEAR_HOOKS) {
            try {
                hook.run();
            } catch (Throwable ignored) {
            }
        }
    }

    /**
     * Clears every runtime client cache (occlusion, font/text, scoreboard, skulls) safely.
     * Invoked on live F9 toggle and config save (Audit M7).
     */
    public static void clearAllClientCaches() {
        LudicrousBootstrap.bumpFontReloadEpoch();
        clearWorldCaches();
        clearFontCaches();
    }

    /**
     * Queries Minecraft 26.2's Blaze3D {@link GpuDevice} safely without touching OpenGL directly.
     * Null-guards GPU name so backend name is never discarded (Audit L1).
     */
    public static void refreshBlaze3dGraphicsInfo() {
        try {
            GpuDevice device = RenderSystem.tryGetDevice();
            if (device != null) {
                DeviceInfo info = device.getDeviceInfo();
                if (info != null) {
                    String backend = info.backendName();
                    if (backend != null && info.isZZeroToOne()) {
                        backend = backend + " (Reversed-Z / 0..1)";
                    }
                    String gpu = info.name() == null ? "Unknown" : info.name();
                    String vendor = info.vendorName();
                    if (vendor != null && !vendor.isBlank() && !gpu.contains(vendor)) {
                        gpu = vendor + " " + gpu;
                    }
                    LudicrousBootstrap.hardwareProfile().updateClientGraphicsInfo(backend, gpu);
                }
            }
        } catch (Throwable ignored) {
            // Blaze3D device may not be created yet during early mod init; refreshed when config screen opens.
        }
    }

    /**
     * Toggles the Ludicrous Master Switch live in-game without restarting, clears all client caches,
     * refreshes chunk visuals for leaf-face culling, and displays a crisp action-bar status message.
     */
    public static void toggleMasterLive() {
        LudicrousConfig updated = LudicrousBootstrap.config().copy();
        updated.general.masterEnabled = !updated.general.masterEnabled;
        LudicrousBootstrap.saveUpdatedConfig(updated);
        clearAllClientCaches();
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
