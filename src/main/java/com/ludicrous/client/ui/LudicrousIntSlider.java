package com.ludicrous.client.ui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;

/**
 * Native vanilla-widget integer slider used in Ludicrous's zero-dependency config screen.
 */
public final class LudicrousIntSlider extends AbstractSliderButton {
    private final int min;
    private final int max;
    private final int step;
    private final IntFunction<Component> formatter;
    private final IntConsumer onChange;
    private int currentValue;

    public LudicrousIntSlider(
        int x,
        int y,
        int width,
        int height,
        int min,
        int max,
        int step,
        int initialValue,
        IntFunction<Component> formatter,
        IntConsumer onChange
    ) {
        super(x, y, width, height, Component.empty(), normalize(initialValue, min, max));
        this.min = min;
        this.max = max;
        this.step = Math.max(1, step);
        this.formatter = formatter;
        this.onChange = onChange;
        this.currentValue = snap(initialValue);
        this.value = normalize(this.currentValue, min, max);
        updateMessage();
    }

    public int currentValue() {
        return currentValue;
    }

    @Override
    protected void updateMessage() {
        setMessage(formatter.apply(currentValue));
    }

    @Override
    protected void applyValue() {
        int next = snap((int) Math.round(min + value * (max - min)));
        if (next != currentValue) {
            currentValue = next;
            onChange.accept(currentValue);
        }
        this.value = normalize(currentValue, min, max);
        updateMessage();
    }

    private int snap(int raw) {
        int clamped = Math.max(min, Math.min(max, raw));
        int offset = clamped - min;
        int snapped = min + Math.round((float) offset / step) * step;
        return Math.max(min, Math.min(max, snapped));
    }

    private static double normalize(int val, int min, int max) {
        if (max <= min) {
            return 0.0;
        }
        return (double) (Math.max(min, Math.min(max, val)) - min) / (double) (max - min);
    }
}
