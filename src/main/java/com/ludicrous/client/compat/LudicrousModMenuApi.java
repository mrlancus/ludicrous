package com.ludicrous.client.compat;

import com.ludicrous.client.ui.LudicrousConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Optional Mod Menu integration entrypoint.
 * Only loaded by Fabric Loader when Mod Menu is installed; safe when Mod Menu is absent.
 */
public final class LudicrousModMenuApi implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return LudicrousConfigScreen::new;
    }
}
