package com.ludicrous.mixin.client.ui;

import com.ludicrous.client.ui.LudicrousConfigScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a compact, unobtrusive "Ludicrous" settings button to the vanilla Options screen ONLY when
 * Mod Menu is not installed—ensuring zero-friction config access with zero required library mods.
 */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenShortcutMixin extends Screen {
    protected OptionsScreenShortcutMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void ludicrous$addStandaloneOptionsButton(CallbackInfo ci) {
        if (FabricLoader.getInstance().isModLoaded("modmenu")) {
            return;
        }
        Button btn = Button.builder(
            Component.literal("Ludicrous..."),
            b -> {
                if (this.minecraft != null) {
                    this.minecraft.gui.setScreen(new LudicrousConfigScreen(this));
                }
            }
        )
            .bounds(this.width - 88, 6, 82, 20)
            .tooltip(Tooltip.create(Component.literal(
                "Open Ludicrous Performance Settings, Presets & Live Telemetry."
            )))
            .build();
        this.addRenderableWidget(btn);
    }
}
