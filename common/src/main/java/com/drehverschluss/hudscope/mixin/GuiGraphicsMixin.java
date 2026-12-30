package com.drehverschluss.hudscope.mixin;

import com.drehverschluss.hudscope.layer.LayerClip;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The clip of a HUD layer that was moved in the layout editor moves with it ({@link LayerClip}). */
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsMixin {
    @ModifyVariable(method = "enableScissor", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private int hudscope$left(int x) {
        return LayerClip.x(x, false);
    }

    @ModifyVariable(method = "enableScissor", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private int hudscope$top(int y) {
        return LayerClip.y(y, false);
    }

    @ModifyVariable(method = "enableScissor", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private int hudscope$right(int x) {
        return LayerClip.x(x, true);
    }

    @ModifyVariable(method = "enableScissor", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private int hudscope$bottom(int y) {
        return LayerClip.y(y, true);
    }
}
