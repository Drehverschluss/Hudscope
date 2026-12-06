package com.drehverschluss.hudscope.config;

import net.minecraft.resources.ResourceLocation;

/**
 * One entry of {@code class_resources.json}.
 *
 * @param effect       effect id
 * @param maxStacks    the number of stacks turns gold at this many
 * @param showDuration show the remaining seconds next to the icon
 */
public record ClassResource(ResourceLocation effect, int maxStacks, boolean showDuration) {
    public ClassResource(String effect, int maxStacks, boolean showDuration) {
        this(ResourceLocation.parse(effect), maxStacks, showDuration);
    }

    @Override
    public String toString() {
        return effect + " " + maxStacks + (showDuration ? " with duration" : "");
    }
}
