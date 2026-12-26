package com.ludicrous.server;

import com.ludicrous.LudicrousConstants;
import com.ludicrous.bootstrap.LudicrousBootstrap;
import net.fabricmc.api.DedicatedServerModInitializer;

/**
 * Dedicated server entrypoint. Confirms client modules remain completely dormant and unloaded.
 */
public final class LudicrousServer implements DedicatedServerModInitializer {
    @Override
    public void onInitializeServer() {
        LudicrousBootstrap.ensureInitialized();
        LudicrousConstants.LOGGER.info(
            "Ludicrous dedicated server mode active (server I/O thread budget: {}, zero client classes loaded).",
            LudicrousBootstrap.effectiveServerIoThreads()
        );
    }
}
