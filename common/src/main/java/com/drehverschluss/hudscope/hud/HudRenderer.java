package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.belt.BeltRenderer;
import com.drehverschluss.hudscope.hud.belt.RollRenderer;
import com.drehverschluss.hudscope.hud.effect.EffectRenderer;
import com.drehverschluss.hudscope.hud.orb.OrbRenderer;
import com.drehverschluss.hudscope.layout.HudPart;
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
    /** Over the world and the layers below the HUD while the layout editor is open, so the HUD stands out. */
    private static final int EDITOR_DIM = 0x90000000;
    /** The layout editor is open: the world is darkened below the HUD. */
    private static volatile boolean dimWorld;

    private HudRenderer() {}

    /** The layout editor: darken the world below the HUD (true) or not. */
    public static void dimWorld(boolean dim) {
        dimWorld = dim;
    }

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
        if (dimWorld) {
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), EDITOR_DIM);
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
        boolean tint = PartTint.begin(g, HudPart.ROLL_CHARGES);
        RollRenderer.render(g, l, s.roll());
        PartTint.end(g, tint);
        Player camera = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        BeltRenderer.items(g, mc.font, l, s, camera, partialTick);
        BeltRenderer.attackIndicator(g, l);
        tint = PartTint.begin(g, HudPart.ARTIFACTS);
        BeltRenderer.artifacts(g, l, s.artifacts(), camera, partialTick);
        PartTint.end(g, tint);
        tint = PartTint.begin(g, HudPart.TEMPERATURE);
        TemperatureRenderer.render(g, l, s, camera.tickCount);
        PartTint.end(g, tint);
        tint = PartTint.begin(g, HudPart.CAST_BAR);
        CastRenderer.bar(g, l);
        PartTint.end(g, tint);
        List<HudState.Resource> resources = ResourceRenderer.fitting(l, s);
        tint = PartTint.begin(g, HudPart.CLASS_RESOURCES);
        ResourceRenderer.render(g, l, s, resources);
        PartTint.end(g, tint);
        EffectRenderer.render(g, l, scale, s, resources.stream().map(HudState.Resource::effect).collect(Collectors.toSet()));
    }
}
