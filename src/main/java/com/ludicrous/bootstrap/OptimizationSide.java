package com.ludicrous.bootstrap;

/**
 * Runtime execution boundary for each optimization module.
 */
public enum OptimizationSide {
    CLIENT("Client Only"),
    COMMON("Client + Server"),
    SERVER("Singleplayer & Server");

    private final String label;

    OptimizationSide(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
