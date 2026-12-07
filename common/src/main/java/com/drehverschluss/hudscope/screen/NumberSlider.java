package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.config.ConfigKey;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.function.DoubleConsumer;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Slider for a number of the config. A value beyond its right end (from the file) is shown and kept until the slider is moved. */
final class NumberSlider extends AbstractSliderButton {
    private final ConfigKey<?> key;
    private final ConfigKey.Slider range;
    private final DoubleConsumer changed;
    private double number;

    NumberSlider(int width, int height, ConfigKey<?> key, ConfigKey.Slider range, double number, DoubleConsumer changed) {
        super(0, 0, width, height, Component.empty(), Mth.clamp((number - range.min()) / (range.max() - range.min()), 0, 1));
        this.key = key;
        this.range = range;
        this.changed = changed;
        this.number = number;
        updateMessage();
    }

    @Override
    protected void updateMessage() {
        setMessage(ConfigTexts.number(key, range, number));
    }

    @Override
    protected void applyValue() {
        long steps = Math.round(value * (range.max() - range.min()) / range.step());
        // rounded, so the file gets 0.15 and not 0.15000000000000002
        double next = Math.min(range.max(), new BigDecimal(range.min() + steps * range.step()).round(new MathContext(10)).doubleValue());
        if (next != number) {
            number = next;
            changed.accept(next);
        }
    }
}
