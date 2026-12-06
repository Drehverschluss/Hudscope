package com.drehverschluss.hudscope.mixin;

import com.drehverschluss.hudscope.hud.ChatLift;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Lifts the chat by raising its bottom margin of 40 GUI pixels, in the drawing and in the mouse mapping (clicks, hover, tags, the
 * line for delayed messages). Purely optical and not required: if another mod changed these places, the chat stays where it is.
 */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    @ModifyExpressionValue(method = "render", at = @At(value = "CONSTANT", args = "intValue=40"))
    private int hudscope$drawMargin(int margin) {
        return margin + ChatLift.draw();
    }

    @ModifyExpressionValue(method = {"screenToChatY", "handleChatQueueClicked"}, at = @At(value = "CONSTANT", args = "doubleValue=40.0"))
    private double hudscope$mouseMargin(double margin) {
        return margin + ChatLift.drawn();
    }
}
