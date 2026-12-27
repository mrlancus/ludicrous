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
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Zero-dependency in-game A/B benchmark hotkey (default: F9) that toggles the Ludicrous Master
 * Switch live without restarting and refreshes terrain meshes automatically.
 * Masks out Caps Lock / Num Lock modifier bits so F9 works reliably on all keyboards (Audit H9).
 */
@Mixin(KeyboardHandler.class)
public final class LiveToggleHotkeyMixin {
    /** Shift (0x01) | Ctrl (0x02) | Alt (0x04) | Super (0x08) — ignores Caps Lock (0x10) and Num Lock (0x20). */
    private static final int LUDICROUS_ACTIVE_MODIFIER_MASK = 0x0F;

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
        if (toggleKey != null && toggleKey.isEnabled() && event.key() == toggleKey.glfwKeyCode()) {
            LudicrousClient.toggleMasterLive();
        }
    }
}
