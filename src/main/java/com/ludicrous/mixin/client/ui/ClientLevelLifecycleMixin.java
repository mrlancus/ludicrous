package com.ludicrous.mixin.client.ui;

import com.ludicrous.client.LudicrousClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Clears all world-scoped client caches (occlusion maps, ClientLevel weak refs, scoreboard/HUD
 * text caches) immediately when changing dimensions or disconnecting to Title Screen (Audit H2, M5).
 */
@Mixin(Minecraft.class)
public final class ClientLevelLifecycleMixin {
    @Inject(method = "setLevel", at = @At("HEAD"))
    private void ludicrous$clearCachesOnSetLevel(ClientLevel level, CallbackInfo ci) {
        LudicrousClient.clearWorldCaches();
    }

    @Inject(method = "clearClientLevel", at = @At("HEAD"))
    private void ludicrous$clearCachesOnDisconnect(Screen screen, CallbackInfo ci) {
        LudicrousClient.clearWorldCaches();
    }
}
