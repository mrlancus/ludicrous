package com.ludicrous;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Shared immutable identifiers and logger for Ludicrous.
 * Safe to load from any side (client, singleplayer, dedicated server, and mixin bootstrap).
 */
public final class LudicrousConstants {
    public static final String MOD_ID = "ludicrous";
    public static final String MOD_NAME = "Ludicrous";
    public static final String CONFIG_FILE_NAME = "ludicrous.json";
    public static final int CURRENT_MILESTONE = 0;
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_NAME);

    private LudicrousConstants() {
    }
}
