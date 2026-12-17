package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.belt.BeltRenderer;
import com.drehverschluss.hudscope.hud.belt.RollRenderer;
import com.drehverschluss.hudscope.hud.effect.EffectRenderer;
import com.drehverschluss.hudscope.hud.orb.OrbRenderer;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;

/**
 * Draws the HUD of layout variant A. Order: belt with divider or XP fill, skills and selection frame ({@link BeltRenderer}) →
 * orbs with grooves, frames and numbers ({@link OrbRenderer}; the frames cover the ends of the belt) → armor shield and
 * level medallion with the XP and their numbers → roll charges ({@link RollRenderer}) → items → attack indicator → artifacts on cooldown → temperature readout
 * ({@link TemperatureRenderer}) → cast
 * bar → class resources ({@link ResourceRenderer}) → effects ({@link EffectRenderer}) → messages of Spell Engine ({@link CastRenderer}).
 * All positions come from {@link Layout}, in the pixels of {@link HudScale}; only the messages are drawn in GUI pixels.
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
            draw(g, l, scale, s, partialTick);
        } finally {
            g.pose().popPose();
        }
        CastRenderer.texts(g, l, scale, s, partialTick);
    }

    private static void draw(GuiGraphics g, Layout l, HudScale scale, HudState s, float partialTick) {
        Minecraft mc = Minecraft.getInstance();
        CastRenderer.update(s.skills(), partialTick);
        BeltRenderer.belt(g, l, s, partialTick);
        if (!l.creative()) {
            OrbRenderer.render(g, mc.font, l, s);
            BeltRenderer.badges(g, mc.font, l, s);
        }
        RollRenderer.render(g, l, s.roll());
        Player camera = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        BeltRenderer.items(g, mc.font, l, s, camera, partialTick);
        BeltRenderer.attackIndicator(g, l);
        BeltRenderer.artifacts(g, l, s.artifacts(), camera, partialTick);
        TemperatureRenderer.render(g, l, s, camera.tickCount);
        CastRenderer.bar(g, l);
        List<HudState.Resource> resources = ResourceRenderer.fitting(l, s);
        ResourceRenderer.render(g, l, s, resources);
        EffectRenderer.render(g, l, scale, s, resources.stream().map(HudState.Resource::effect).collect(Collectors.toSet()));
    }
}
