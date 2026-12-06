package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.config.ChatLiftMode;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.effect.EffectBlock;
import com.drehverschluss.hudscope.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.Mth;

/**
 * How far the chat is lifted, so it does not cover the left orb and the effects next to it or two rows above it. It does not depend on the
 * effects the player has right now, so the chat does not jump. Only if the GUI is too low for the open chat (GUI scale 4 at 1080p),
 * the open chat is lifted less than the closed one. The mixin {@code ChatComponentMixin} adds the lift to the bottom margin of the
 * chat, in the drawing and in the mouse mapping.
 */
public final class ChatLift {
    public static final String CHATDECK = "chatdeck";

    /** Vanilla: distance of the chat from the bottom edge, and how far its background is wider than {@code getWidth()}. */
    private static final int VANILLA_MARGIN = 40;
    private static final int BACKGROUND_EXTRA = 12;
    private static final int GAP = 2;

    /** Lift of the last drawn chat. The mouse uses this value, so clicks always hit what is on the screen. */
    private static int drawn;

    private ChatLift() {}

    /** Called when the chat is drawn. */
    public static int draw() {
        drawn = Hud.isActive() ? lift(HudscopeConfig.chatLift(), Services.PLATFORM.isModLoaded(CHATDECK)) : 0;
        return drawn;
    }

    /** The lift the mouse has to use. */
    public static int drawn() {
        return drawn;
    }

    /** @param chatMod a chat mod with its own chat position is installed; AUTO leaves the chat to it */
    static int lift(ChatLiftMode mode, boolean chatMod) {
        Minecraft mc = Minecraft.getInstance();
        HudScale scale = HudScale.current();
        if (mode == ChatLiftMode.NEVER || mode == ChatLiftMode.AUTO && (chatMod || !coversHud(mc.options, scale))) {
            return 0;
        }
        int wanted = scale.toGui(EffectBlock.chatUp(scale)) + GAP - VANILLA_MARGIN;
        // the chat must not leave the screen at the top
        int chatHeight = Mth.ceil(mc.gui.getChat().getHeight() * mc.options.chatScale().get());
        int room = mc.getWindow().getGuiScaledHeight() - VANILLA_MARGIN - chatHeight - GAP;
        return Math.max(0, Math.min(wanted, room));
    }

    /** The background of the chat reaches the ring of the left orb (its spikes do not count) or the effects beside it. */
    private static boolean coversHud(Options options, HudScale scale) {
        double chatScale = options.chatScale().get();
        double chatRight = ChatComponent.getWidth(options.chatWidth().get()) + BACKGROUND_EXTRA * chatScale;
        double hudLeft = (scale.width() / 2 + EffectBlock.chatLeft(scale)) * scale.hud() / scale.gui();
        return chatRight > hudLeft;
    }
}
