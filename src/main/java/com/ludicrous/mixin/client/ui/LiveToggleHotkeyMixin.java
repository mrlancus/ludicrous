package com.ludicrous.mixin.client.ui;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import com.ludicrous.client.LudicrousClient;
import com.ludicrous.config.QuickToggleKey;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zero-dependency in-game A/B benchmark hotkey (default: F9) that toggles the Ludicrous Master
 * Switch live without restarting and refreshes terrain meshes automatically.
 * Uses {@link InputConstants} constants so both MC 26.2 (GLFW) and MC 26.3 (SDL3) keycodes and
 * modifier bitmasks work identically while masking out Caps Lock / Num Lock.
 */
@Mixin(KeyboardHandler.class)
public final class LiveToggleHotkeyMixin {
    @Unique
    private static final int LUDICROUS_ACTIVE_MODIFIER_MASK =
        InputConstants.MOD_SHIFT | InputConstants.MOD_CONTROL | InputConstants.MOD_ALT | InputConstants.MOD_SUPER;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"))
    private void ludicrous$handleLiveToggleKey(long window, int action, KeyEvent event, CallbackInfo ci) {
        if (action != InputConstants.PRESS || event == null || (event.modifiers() & LUDICROUS_ACTIVE_MODIFIER_MASK) != 0) {
            return;
        }
        if (this.minecraft == null || this.minecraft.getWindow() == null
            || window != this.minecraft.getWindow().handle()
            || this.minecraft.level == null
            || this.minecraft.gui == null || this.minecraft.gui.screen() != null) {
            return;
        }

        QuickToggleKey toggleKey = LudicrousBootstrap.config().general.liveToggleKey;
        if (toggleKey != null && toggleKey.isEnabled() && event.key() == ludicrous$resolveKeyCode(toggleKey)) {
            LudicrousClient.toggleMasterLive();
        }
    }

    @Unique
    private static int ludicrous$resolveKeyCode(QuickToggleKey key) {
        if (key == QuickToggleKey.F9) {
            return InputConstants.KEY_F9;
        }
        if (key == QuickToggleKey.F10) {
            return InputConstants.KEY_F10;
        }
        if (key == QuickToggleKey.F12) {
            return InputConstants.KEY_F12;
        }
        return -1;
    }
}
