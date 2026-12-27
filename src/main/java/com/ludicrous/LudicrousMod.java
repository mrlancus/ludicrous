package com.ludicrous;

import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.fabricmc.api.ModInitializer;

/**
 * Universal entrypoint executed on Client, Singleplayer, and Dedicated Servers.
 * Must NEVER reference client-only classes.
 */
public final class LudicrousMod implements ModInitializer {
    @Override
    public void onInitialize() {
        LudicrousBootstrap.ensureInitialized();
        com.ludicrous.common.memory.BlockStateDeduplicator.clearBootstrapInternMaps();
        LudicrousConstants.LOGGER.info(
            "Ludicrous initialized (universal mode, 100% vanilla parity, config: {})",
            LudicrousBootstrap.configPath()
        );
    }
}
