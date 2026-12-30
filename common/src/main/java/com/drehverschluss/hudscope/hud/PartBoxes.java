package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.effect.EffectBlock;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.SkillBars;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * The shown parts of the HUD as boxes, for the displays that have to make room for them (the chat, Cold Sweat's food effects), in HUD
 * pixels. A box reaches up to what the graphic of the part has above its place (crown); the places of the cast bar line count also while
 * nothing is in them, so the chat does not jump.
 */
final class PartBoxes {
    /**
     * @param unit     the part the box belongs to for the chat: an effect block attached to its orb is one unit with it
     * @param standard the part is where the standard layout has it ({@link #standard}); the displays count such parts as before the
     *                 layout could be changed (the chat only the left orb with its effects, the food effects only the right orb and the
     *                 effects drawn beside it), so they stay where they were in the standard layout. The skill bars and what they lift
     *                 (the cast bar with everything beside it) always count
     */
    record Box(int x0, int y0, int x1, int y1, HudPart unit, boolean standard) {}

    private PartBoxes() {}

    /**
     * @param s          the state of the last frame (the temperature readout counts only while it is shown); null: none
     * @param orbs       the orbs count (the chat leaves their places free also in creative, where they are not drawn)
     * @param ringOnly   an orb counts from its ring on, without spikes and claws (chat); else with the decorations at its outer side
     * @param effects    the blocks of effects with what they reserve (the chat; the food effects use what the effects covered)
     */
    static List<Box> of(Layout l, HudScale scale, HudState s, boolean orbs, boolean ringOnly, boolean effects) {
        List<Box> boxes = new ArrayList<>();
        HudLayout parts = l.parts();
        place(boxes, parts, HudPart.BELT, l.crown());
        for (HudPart bar : SkillBars.BARS) {
            if (SkillBars.shown(bar, l.skillRow())) {
                place(boxes, parts, bar, ThemeManager.edges(ThemePart.SKILL_FRAME).up());
            }
        }
        place(boxes, parts, HudPart.CAST_BAR, l.castbar().up());
        if (l.artifactsShown()) {
            place(boxes, parts, HudPart.ARTIFACTS, 0);
        }
        if (l.resourcesShown()) {
            place(boxes, parts, HudPart.CLASS_RESOURCES, 0);
        }
        if (s != null && TemperatureRenderer.shown(s)) {
            place(boxes, parts, HudPart.TEMPERATURE, 0);
        }
        if (l.shieldShown()) {
            place(boxes, parts, HudPart.SHIELD, Math.max(ThemeManager.edges(ThemePart.ARMOR_SHIELD).up(), ThemeManager.edges(ThemePart.ARMOR_SHIELD_TOUGH).up()));
        }
        if (l.medallionShown()) {
            place(boxes, parts, HudPart.MEDALLION, ThemeManager.edges(ThemePart.LEVEL_MEDALLION).up());
        }
        if (l.rollsReserved()) {
            place(boxes, parts, HudPart.ROLL_CHARGES, 0);
        }
        if (orbs) {
            for (HudPart orb : new HudPart[] {HudPart.LEFT_ORB, HudPart.RIGHT_ORB}) {
                HudLayout.Rect r = parts.place(orb);
                int outer = l.sized(l.orb().left(), orb);
                int ring = parts.sized() ? (int) (RING * parts.scale(orb)) : RING;
                boolean left = orb == HudPart.LEFT_ORB;
                int x0 = ringOnly ? r.x() + ring : r.x() - (left ? outer : 0);
                int x1 = ringOnly ? r.right() - ring : r.right() + (left ? 0 : outer);
                boxes.add(new Box(x0, r.y() - l.sized(l.orb().up(), orb), x1, r.bottom(), orb, standard(parts, orb)));
            }
        }
        if (effects) {
            for (boolean left : new boolean[] {true, false}) {
                EffectBlock block = EffectBlock.of(left, scale, l);
                if (block != null) {
                    HudLayout.Rect r = block.reserved();
                    HudPart part = left ? HudPart.GOOD_EFFECTS : HudPart.BAD_EFFECTS;
                    boxes.add(new Box(r.x(), block.chatTop(), r.right(), r.bottom(), unit(left), standard(parts, part)));
                }
            }
        }
        return boxes;
    }

    /** The ring of an orb begins this far inside its place (left: {@link Layout#ORB_RING_LEFT}; the right one is mirrored). */
    private static final int RING = Layout.ORB_RING_LEFT - Layout.ORB_LEFT_X + Layout.ORB_CENTER;

    /** The unit of an effect block for the chat: its orb while attached, else the block itself. */
    static HudPart unit(boolean left) {
        HudPart part = left ? HudPart.GOOD_EFFECTS : HudPart.BAD_EFFECTS;
        return HudLayout.placement(part).attached() ? (left ? HudPart.LEFT_ORB : HudPart.RIGHT_ORB) : part;
    }

    /**
     * The part is where the standard layout has it: it and every part it hangs on are at their default places and have no size of their own.
     * The size of the belt does not matter, everything on it grows with it.
     */
    static boolean standard(HudLayout parts, HudPart part) {
        for (HudPart p = part; p != null; p = p.parent()) {
            if (!parts.atDefault(p) || p.parent() != null && HudLayout.placement(p).scale() != 1) {
                return false;
            }
        }
        return true;
    }

    private static void place(List<Box> boxes, HudLayout parts, HudPart part, int crown) {
        HudLayout.Rect r = parts.place(part);
        boxes.add(new Box(r.x(), r.y() - (parts.sized() ? Mth.ceil(crown * parts.scale(part)) : crown), r.right(), r.bottom(), part, !lifted(parts, part) && standard(parts, part)));
    }

    /** A skill bar, or a part of the cast bar line above one. */
    private static boolean lifted(HudLayout parts, HudPart part) {
        if (part.skillBar()) {
            return true;
        }
        for (HudPart p = part; p != null; p = p.parent()) {
            if (p == HudPart.CAST_BAR) {
                return SkillBars.castBarRaise(parts.skillRow()) > 0;
            }
        }
        return false;
    }
}
