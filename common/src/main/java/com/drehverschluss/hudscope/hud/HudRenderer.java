package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.belt.BeltRenderer;
import com.drehverschluss.hudscope.hud.orb.OrbRenderer;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * Draws the HUD of layout variant A. Order: belt with skill frames, XP fill and selection frame ({@link BeltRenderer}) →
 * orbs with grooves, frames and numbers ({@link OrbRenderer}; the frames cover the ends of the belt) → armor shield and
 * level medallion with their numbers → items → attack indicator. Skills (phase 5), diamonds, cast bar, class resource
 * (phase 5/6) and effects (phase 7) come later. All positions come from {@link Layout}, in the pixels of {@link HudScale}.
 */
public final class HudRenderer {
    private HudRenderer() {}

    /** The own GUI layer. Checks F1, spectator, a missing player and the config itself (vanilla conditions do not apply). */
    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        if (!Hud.shouldDraw()) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        HudState s = StateCollector.frame(partialTick);
        if (s == null) {
            return;
        }
        HudScale scale = HudScale.current();
        Layout l = Layout.of(scale.width(), scale.height(), s.skills().rowVisible(), s.creativeLayout());
        g.pose().pushPose();
        try {
            scale.apply(g);
            draw(g, l, s, partialTick);
        } finally {
            g.pose().popPose();
        }
    }

    private static void draw(GuiGraphics g, Layout l, HudState s, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        BeltRenderer.belt(g, l, s);
        if (!l.creative()) {
            OrbRenderer.render(g, mc.font, l, s);
            BeltRenderer.badges(g, mc.font, l, s);
        }
        Player camera = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        BeltRenderer.items(g, mc.font, l, s, camera, partialTick);
        BeltRenderer.attackIndicator(g, l);
    }
}
