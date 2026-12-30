package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.ThemeDraw;
import com.drehverschluss.hudscope.hud.orb.OrbRenderer;
import com.drehverschluss.hudscope.layout.HudLayers;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.theme.Cells;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.Theme;
import com.drehverschluss.hudscope.theme.ThemeAnimation;
import com.drehverschluss.hudscope.theme.ThemePart;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Which animations of the belt cannot be seen because an orb in front of the belt covers every GUI pixel they ever draw on: with its glass, which
 * is opaque everywhere (liquid, empty glass, ice, soot; shader and fallback alike), or with opaque pixels of its frame. The open groove never
 * counts. Looked up once per animation and kept until belt, orbs or theme change.
 */
final class HiddenAnimations {
    /** What the answers depend on. */
    private record Where(Theme theme, boolean flat, int leftX, int leftY, int rightX, int rightY, boolean leftInFront, boolean rightInFront, ThemeDraw.Clip clip) {}

    private static Where where;
    private static final Map<ThemeAnimation, Boolean> KNOWN = new IdentityHashMap<>();

    private HiddenAnimations() {}

    /** Before the animations of the belt are drawn. */
    static void update(Layout l, Theme theme) {
        // the middle pixels of the orbs, from the place of the belt
        Where here = new Where(theme, !l.skillRow(), l.leftOrbX() - l.beltLeft(), l.leftOrbY() - l.beltTop(), l.rightOrbX() - l.beltLeft(),
                l.rightOrbY() - l.beltTop(), inFront(l, HudPart.LEFT_ORB), inFront(l, HudPart.RIGHT_ORB), Layout.orbClip());
        if (!here.equals(where)) {
            where = here;
            KNOWN.clear();
        }
    }

    /** With a size of its own an orb covers other pixels than the ones compared here, so then nothing counts as covered. */
    private static boolean inFront(Layout l, HudPart orb) {
        return !l.creative() && HudLayers.inFront(orb, HudPart.BELT) && sameSize(l, orb);
    }

    private static boolean sameSize(Layout l, HudPart orb) {
        return !l.parts().sized() || HudLayout.inBeltGroup(orb) && l.parts().scale(orb) == l.parts().scale(HudPart.BELT);
    }

    static boolean hidden(ThemeAnimation animation) {
        return KNOWN.computeIfAbsent(animation, HiddenAnimations::find);
    }

    private static boolean find(ThemeAnimation animation) {
        if (!where.leftInFront && !where.rightInFront) {
            return false;
        }
        Cells cells = animation.cells();
        for (int i = cells.bits().nextSetBit(0); i >= 0; i = cells.bits().nextSetBit(i + 1)) {
            int x = cells.x() + i % cells.width();
            int y = cells.y() + i / cells.width();
            if (!(where.leftInFront && covered(x - where.leftX, y - where.leftY, false) || where.rightInFront && covered(x - where.rightX, y - where.rightY, true))) {
                return false;
            }
        }
        return true;
    }

    /**
     * A GUI pixel, from the middle pixel of an orb. A pixel of the frame only counts with opaque neighbours: the picture is drawn smaller than it
     * is, so the edge of an opaque area is a little transparent.
     */
    private static boolean covered(int dx, int dy, boolean right) {
        if (glass(dx, dy)) {
            return true;
        }
        for (int ny = -1; ny <= 1; ny++) {
            for (int nx = -1; nx <= 1; nx++) {
                if (!glass(dx + nx, dy + ny) && !frame(dx + nx, dy + ny, right)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean glass(int dx, int dy) {
        Graphic frame = where.theme.part(ThemePart.ORB_FRAME);
        return dx * dx + dy * dy < (frame != null && frame.softGlass() ? OrbRenderer.SOFT_GLASS_PIXELS : OrbRenderer.GLASS_PIXELS);
    }

    private static boolean frame(int dx, int dy, boolean right) {
        int x = dx + OrbRenderer.FRAME_CENTER;
        int y = dy + OrbRenderer.FRAME_CENTER;
        ThemeDraw.Clip clip = where.clip;
        if (x < clip.x0() || y < clip.y0() || x >= clip.x1() || y >= clip.y1()) {
            return false;
        }
        boolean mirrored = right && where.theme.rightFrame() == null;
        Cells cells = right && !mirrored ? where.theme.rightFrameCells() : where.theme.frameCells();
        return cells != null && cells.at(mirrored ? OrbRenderer.FRAME_SIZE - 1 - x : x, y);
    }
}
