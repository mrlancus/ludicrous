package com.ludicrous.mixin.client.ui;

import com.ludicrous.client.ui.LudicrousConfigScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds a compact, unobtrusive localized "Ludicrous..." settings button to the vanilla Options
 * screen ONLY when Mod Menu is not installed—ensuring zero-friction config access with zero
 * required library mods (Audit L8).
 */
@Mixin(OptionsScreen.class)
public abstract class OptionsScreenShortcutMixin extends Screen {
    @Unique
    private Button ludicrous$optionsButton;

    protected OptionsScreenShortcutMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void ludicrous$addStandaloneOptionsButton(CallbackInfo ci) {
        if (FabricLoader.getInstance().isModLoaded("modmenu")) {
            this.ludicrous$optionsButton = null;
            return;
        }
        Button btn = Button.builder(
            Component.translatable("screen.ludicrous.options_button"),
            b -> {
                if (this.minecraft != null) {
                    this.minecraft.gui.setScreen(new LudicrousConfigScreen(this));
                }
            }
        )
            .bounds(Math.max(6, this.width - 88), 6, 82, 20)
            .tooltip(Tooltip.create(Component.translatable("screen.ludicrous.options_tooltip")))
            .build();
        this.ludicrous$optionsButton = this.addRenderableWidget(btn);
    }

    @Inject(method = "repositionElements", at = @At("TAIL"))
    private void ludicrous$repositionStandaloneOptionsButton(CallbackInfo ci) {
        if (this.ludicrous$optionsButton != null) {
            this.ludicrous$optionsButton.setPosition(Math.max(6, this.width - 88), 6);
        }
    }
}
