package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.config.ChatLiftMode;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.platform.Services;
import com.drehverschluss.hudscope.state.StateCollector;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.util.Mth;

/**
 * How far the chat is lifted, so it does not cover the parts of the HUD in its width: the left orb with the effects next to it (or two
 * rows above it), a moved or detached part. It does not depend on the effects the player has right now, so the chat does not jump. Only
 * if the GUI is too low for the open chat (GUI scale 4 at 1080p), the open chat is lifted less than the closed one. The mixin {@code ChatComponentMixin} adds the lift to the bottom margin of the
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

    /**
     * @param chatMod a chat mod with its own chat position is installed; AUTO leaves the chat to it
     */
    static int lift(ChatLiftMode mode, boolean chatMod) {
        if (mode == ChatLiftMode.NEVER || mode == ChatLiftMode.AUTO && chatMod) {
            return 0;
        }
        Minecraft mc = Minecraft.getInstance();
        HudScale scale = HudScale.current();
        Layout l = Hud.layout(scale);
        // what the chat must not cover: the shown parts in the lower half that its background reaches (an orb from its ring on, with
        // the effect block attached to it); ALWAYS: the left orb with its effects in any case. Of the parts at their standard places only
        // the left orb with its effects counts, as before the layout could be changed, so the chat stays where it was in the standard layout
        Options options = mc.options;
        double chatScale = options.chatScale().get();
        double chatRight = (ChatComponent.getWidth(options.chatWidth().get()) + BACKGROUND_EXTRA * chatScale) * scale.gui() / scale.hud();
        // (a left orb smaller than the belt no longer reaches above it, so then the others count too)
        boolean all = l.parts().scale(HudPart.LEFT_ORB) < l.parts().scale(HudPart.BELT);
        List<PartBoxes.Box> boxes = PartBoxes.of(l, scale, StateCollector.latest(), true, true, true).stream()
                .filter(b -> b.y1() > scale.height() / 2 && (all || !b.standard() || b.unit() == HudPart.LEFT_ORB)).toList();
        Set<HudPart> covered = EnumSet.noneOf(HudPart.class);
        boxes.stream().filter(b -> b.x0() < chatRight).forEach(b -> covered.add(b.unit()));
        if (mode == ChatLiftMode.ALWAYS) {
            covered.add(HudPart.LEFT_ORB);
        }
        int top = boxes.stream().filter(b -> covered.contains(b.unit())).mapToInt(PartBoxes.Box::y0).min().orElse(Integer.MAX_VALUE);
        if (top == Integer.MAX_VALUE) {
            return 0;
        }
        int wanted = scale.toGui(scale.height() - top) + GAP - VANILLA_MARGIN;
        // the chat must not leave the screen at the top
        int chatHeight = Mth.ceil(mc.gui.getChat().getHeight() * chatScale);
        int room = mc.getWindow().getGuiScaledHeight() - VANILLA_MARGIN - chatHeight - GAP;
        return Math.max(0, Math.min(wanted, room));
    }
}
