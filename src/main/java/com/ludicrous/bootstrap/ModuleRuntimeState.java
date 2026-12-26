package com.ludicrous.bootstrap;

/**
 * Live effective status of an optimization module for transparent reporting in logs and Mod Menu UI.
 */
public enum ModuleRuntimeState {
    ACTIVE("ACTIVE", 0xFF55FF88),
    CONFIGURED_UPCOMING("READY", 0xFF55D6FF),
    DISABLED_BY_USER("OFF", 0xFFAAAAAA),
    YIELDED_TO_MOD("YIELDED", 0xFFFFCC55),
    INACTIVE_WRONG_SIDE("DORMANT", 0xFF8888AA);

    private final String badge;
    private final int argbColor;

    ModuleRuntimeState(String badge, int argbColor) {
        this.badge = badge;
        this.argbColor = argbColor;
    }

    public String badge() {
        return badge;
    }

    public int argbColor() {
        return argbColor;
    }
}
