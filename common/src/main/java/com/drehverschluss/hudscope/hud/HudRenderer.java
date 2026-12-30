package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.belt.BeltRenderer;
import com.drehverschluss.hudscope.hud.belt.RollRenderer;
import com.drehverschluss.hudscope.hud.belt.SkillRenderer;
import com.drehverschluss.hudscope.hud.effect.EffectRenderer;
import com.drehverschluss.hudscope.hud.orb.OrbRenderer;
import com.drehverschluss.hudscope.layout.HudLayers;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.opengl.GL11;

/**
 * Draws the HUD of layout variant A: one group per part ({@link HudPart}), in the order of their layers ({@link HudLayers}), then the messages
 * of the spell mod ({@link CastRenderer}), which are always on top. The groups, in the default order:
 * <ul>
 *     <li>belt with divider or XP fill, skills, selection frame, frost and soot on its ends, the items and the attack indicator in its
 *     right column ({@link BeltRenderer});</li>
 *     <li>the skill bars 2 and 3 ({@link SkillRenderer});</li>
 *     <li>each orb with its groove, frame, steam and number ({@link OrbRenderer}; the frames cover the ends of the belt);</li>
 *     <li>armor shield with the toughness and its number, level medallion with the XP and the level;</li>
 *     <li>roll charges ({@link RollRenderer}), artifacts on cooldown with the attack indicator on their third place, temperature readout
 *     ({@link TemperatureRenderer}), cast bar, class resources ({@link ResourceRenderer}), the two effect blocks ({@link EffectRenderer}).</li>
 * </ul>
 * A number belongs to its part, but the belt never hides one: if a part lies behind the belt, its number (armor, level, the ones of the orbs)
 * is drawn right after the belt.
 * <p>
 * Every group is drawn with the pose of its part ({@link HudLayout#in}), so a part can have a size.
 * <p>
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

    /** Before all HUD layers, so those of other mods are not darkened either. */
    public static void drawDim(GuiGraphics g) {
        if (dimWorld && Hud.shouldDraw()) {
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), EDITOR_DIM);
        }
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
        HudScale scale = HudScale.current();
        Layout l = Layout.of(scale, s.skills().rowVisible(), s.creativeLayout());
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
        Player camera = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        CastRenderer.update(s.skills(), partialTick);
        AnimationClocks.update(ThemeManager.active(), s);
        if (!l.creative()) {
            OrbRenderer.update(s);
        }
        List<HudState.Resource> resources = ResourceRenderer.fitting(l, s);
        EffectRenderer.update(l, scale, s, resources.stream().map(HudState.Resource::effect).collect(Collectors.toSet()));

        List<HudPart> order = HudLayers.order();
        int belt = order.indexOf(HudPart.BELT);
        for (int i = 0; i < order.size(); i++) {
            HudPart part = order.get(i);
            boolean number = i > belt;
            boolean[] items = new boolean[1];
            // one after the other both orbs are drawn in one pass, unless one lies over the other or they have different sizes
            boolean both = orb(part) && !l.creative() && i + 1 < order.size() && orb(order.get(i + 1)) && l.orbsTogether();
            if (part.floating()) {
                items[0] = EffectRenderer.draw(g, part == HudPart.GOOD_EFFECTS);
            } else {
                l.parts().in(g, part, () -> items[0] = part(g, mc.font, l, s, part, both, number, camera, partialTick, resources));
            }
            if (both) {
                i++;
            }
            endGroup(g, items[0]);
            if (part == HudPart.BELT && i > 0) {
                numbersBehind(g, mc.font, l, s, order.subList(0, i));
                endGroup(g, false);
            }
        }
    }

    /** Draws one part (or both orbs), where it is without sizes; returns whether items were drawn. */
    private static boolean part(GuiGraphics g, Font font, Layout l, HudState s, HudPart part, boolean both, boolean number, Player camera, float partialTick,
            List<HudState.Resource> resources) {
        switch (part) {
            case BELT -> {
                return belt(g, font, l, s, camera, partialTick);
            }
            case SKILL_BAR_2, SKILL_BAR_3 -> {
                if (l.skillBarShown(part)) {
                    tinted(g, part, () -> SkillRenderer.bar(g, l, part, s.skills(), partialTick));
                }
            }
            case LEFT_ORB, RIGHT_ORB -> {
                if (!l.creative()) {
                    boolean left = both || part == HudPart.LEFT_ORB;
                    boolean right = both || part == HudPart.RIGHT_ORB;
                    OrbRenderer.draw(g, l, left, right);
                    if (number) {
                        OrbRenderer.numbers(g, font, l, s, left, right);
                    }
                }
            }
            case SHIELD -> {
                BeltRenderer.shield(g, l, s);
                if (number) {
                    BeltRenderer.armor(g, font, l, s);
                }
            }
            case MEDALLION -> {
                BeltRenderer.medallion(g, l, s);
                if (number) {
                    BeltRenderer.level(g, font, l, s);
                }
            }
            case ROLL_CHARGES -> tinted(g, part, () -> RollRenderer.render(g, l, s.roll()));
            case ARTIFACTS -> {
                return artifacts(g, l, s, camera, partialTick);
            }
            case TEMPERATURE -> tinted(g, part, () -> TemperatureRenderer.render(g, l, s, camera.tickCount));
            case CAST_BAR -> tinted(g, part, () -> CastRenderer.bar(g, l));
            case CLASS_RESOURCES -> tinted(g, part, () -> ResourceRenderer.render(g, l, s, resources));
            // the effect blocks have poses of their own (EffectRenderer.draw)
            case GOOD_EFFECTS, BAD_EFFECTS -> { }
        }
        return false;
    }

    /** The numbers of the parts that lie behind the belt. */
    private static void numbersBehind(GuiGraphics g, Font font, Layout l, HudState s, List<HudPart> behind) {
        for (HudPart part : behind) {
            switch (part) {
                case LEFT_ORB, RIGHT_ORB -> {
                    if (!l.creative()) {
                        l.parts().in(g, part, () -> OrbRenderer.numbers(g, font, l, s, part == HudPart.LEFT_ORB, part == HudPart.RIGHT_ORB));
                    }
                }
                case SHIELD -> l.parts().in(g, part, () -> BeltRenderer.armor(g, font, l, s));
                case MEDALLION -> l.parts().in(g, part, () -> BeltRenderer.level(g, font, l, s));
                default -> { }
            }
        }
    }

    private static boolean orb(HudPart part) {
        return part == HudPart.LEFT_ORB || part == HudPart.RIGHT_ORB;
    }

    private static void tinted(GuiGraphics g, HudPart part, Runnable drawing) {
        boolean tint = PartTint.begin(g, part);
        drawing.run();
        PartTint.end(g, tint);
    }

    /** Everything in the belt; returns whether items were drawn. */
    private static boolean belt(GuiGraphics g, Font font, Layout l, HudState s, Player camera, float partialTick) {
        BeltRenderer.belt(g, l, s, partialTick);
        if (!l.creative()) {
            OrbRenderer.beltEnds(g, l);
        }
        boolean items = BeltRenderer.items(g, font, l, s, camera, partialTick);
        if (!BeltRenderer.attackIndicatorAbove(l)) {
            BeltRenderer.attackIndicator(g, l);
        }
        return items;
    }

    /** The artifacts and, where it has to leave the belt, the attack indicator on their third place; returns whether items were drawn. */
    private static boolean artifacts(GuiGraphics g, Layout l, HudState s, Player camera, float partialTick) {
        if (BeltRenderer.attackIndicatorAbove(l)) {
            BeltRenderer.attackIndicator(g, l);
        }
        boolean tint = PartTint.begin(g, HudPart.ARTIFACTS);
        boolean items = BeltRenderer.artifacts(g, l, s.artifacts(), camera, partialTick);
        PartTint.end(g, tint);
        return items;
    }

    /**
     * The next group has to lie in front of this one. ImmediatelyFast collects what is drawn and would put it out of order, so it has to go
     * out now. The GUI is drawn with the depth test, and items stand 150 in front of everything else (their count 200): without clearing
     * the depth they would stay in front of every group drawn after them.
     */
    private static void endGroup(GuiGraphics g, boolean items) {
        g.flush();
        if (items) {
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }
}
