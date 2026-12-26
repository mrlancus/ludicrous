package com.ludicrous.config;

/**
 * Configurable zero-dependency in-game hotkey for instant live A/B benchmarking
 * (toggles Ludicrous Master Switch ON/OFF and refreshes chunks without restarting).
 */
public enum QuickToggleKey {
    F9("F9", 298),
    F10("F10", 299),
    F12("F12", 301),
    OFF("Disabled", -1);

    private final String displayName;
    private final int glfwKeyCode;

    QuickToggleKey(String displayName, int glfwKeyCode) {
        this.displayName = displayName;
        this.glfwKeyCode = glfwKeyCode;
    }

    public String displayName() {
        return displayName;
    }

    public int glfwKeyCode() {
        return glfwKeyCode;
    }

    public boolean isEnabled() {
        return glfwKeyCode > 0;
    }
}
