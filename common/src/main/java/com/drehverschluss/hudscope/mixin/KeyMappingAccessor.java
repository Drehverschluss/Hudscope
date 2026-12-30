package com.drehverschluss.hudscope.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The number of presses nobody asked for yet, so a slot can press a key mapping that has no key. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    @Accessor("clickCount")
    int hudscope$getClickCount();

    @Accessor("clickCount")
    void hudscope$setClickCount(int count);
}
