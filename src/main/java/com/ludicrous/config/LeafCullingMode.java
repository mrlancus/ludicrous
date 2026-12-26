package com.ludicrous.config;

/**
 * Controls how aggressively interior leaf faces are culled to reduce GPU fragment overdraw.
 */
public enum LeafCullingMode {
    OFF("Off (Vanilla)", "Renders every leaf face identically to vanilla."),
    HOLLOW("Hollow", "Skips interior leaf faces completely surrounded by opaque leaves."),
    CHECKERED("Checkered", "Skips alternating interior leaf faces for a subtle, high-efficiency fillrate cut."),
    DEPTH_2("Depth 2", "Renders up to 2 layers of leaf depth; strong fillrate savings in dense forests."),
    DEPTH_1("Depth 1 (Fastest)", "Renders only outer leaf surfaces; maximum Intel iGPU relief in forests.");

    private final String displayName;
    private final String description;

    LeafCullingMode(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public LeafCullingMode next() {
        LeafCullingMode[] values = values();
        return values[(ordinal() + 1) % values.length];
    }
}
