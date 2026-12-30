package com.drehverschluss.hudscope.mixin;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Sets an option for the moment one example is drawn, without anybody being told ({@code layer.LayerSamples}). */
@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor {
    @Accessor("value")
    void hudscope$value(Object value);
}
