package com.drehverschluss.hudscope.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets a HUD layer believe for one dry run that the screen is larger, to see what it hangs on ({@code LayerControl}). */
@Mixin(Window.class)
public interface WindowAccessor {
    @Accessor("guiScaledWidth")
    void hudscope$setGuiScaledWidth(int width);

    @Accessor("guiScaledHeight")
    void hudscope$setGuiScaledHeight(int height);
}
