package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Layout;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.util.Mth;

/**
 * The places of the movable HUD parts for one frame, from the placements of the config and the anchor tree ({@link HudPart}), in HUD
 * pixels. A part attached to its parent sits at its dock point + base offset + deviation; a detached one at its screen anchor + offset.
 * Then every place is moved so that it lies wholly on the screen (the config stays; a larger window shows it where it was). A child
 * hangs on the place of its parent after that move, so it stays with what is seen.
 * <p>
 * The default layout (every placement {@link Placement#DEFAULT}) gives exactly the places of layout variant A.
 *
 * @param width    screen width in HUD pixels
 * @param height   screen height in HUD pixels
 * @param skillRow the belt has the skill row
 */
public record HudLayout(int width, int height, boolean skillRow, Map<HudPart, Rect> places, Map<HudPart, Rect> defaults) {
    /** A place: left, top, width, height. */
    public record Rect(int x, int y, int w, int h) {
        /** Both have at least one pixel in common. */
        public boolean overlaps(Rect other) {
            return x < other.right() && other.x < right() && y < other.bottom() && other.y < bottom();
        }

        public int right() {
            return x + w;
        }

        public int bottom() {
            return y + h;
        }

        public Rect moved(int dx, int dy) {
            return new Rect(x + dx, y + dy, w, h);
        }
    }

    /** Free GUI pixels at both sides of the belt group before the HUD is drawn a step smaller ({@code HudScale}). */
    public static final int SIDE_MARGIN = 2;

    /** The default layout without the shifts for the decorations of the cast bar (tests, the editor's first look). */
    public static HudLayout of(int width, int height, boolean skillRow) {
        return of(width, height, skillRow, false, 0, 0);
    }

    /**
     * @param creative   creative layout: no medallion, so the roll charges stay in the flat belt
     * @param shiftLeft  how far the artifacts (and with them the temperature readout) move left for the frame of the cast bar, while they
     *                   are attached to it ({@code Layout.artifactShift})
     * @param shiftRight the same for the class resources, to the right
     */
    public static HudLayout of(int width, int height, boolean skillRow, boolean creative, int shiftLeft, int shiftRight) {
        Map<HudPart, Rect> places = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> defaults = new EnumMap<>(HudPart.class);
        for (HudPart part : HudPart.values()) {
            if (part.floating()) {
                continue;
            }
            Placement p = placement(part);
            int w = part.width(p.attached());
            int h = part.height(skillRow);
            Rect standard = standard(part, places, width, height, skillRow, creative, w, h, shiftLeft, shiftRight);
            Rect place = p.attached() ? standard.moved(p.x(), p.y())
                    : new Rect(p.anchor().resolveX(width, w, p.x()), p.anchor().resolveY(height, h, p.y()), w, h);
            defaults.put(part, standard);
            places.put(part, onScreen(place, width, height));
        }
        return new HudLayout(width, height, skillRow, places, defaults);
    }

    /**
     * The default place of an attached part on its parent as it is now. Special cases while the part hangs on the belt (as before the
     * layout could be changed):
     * <ul>
     *     <li>the artifacts and the class resources move outwards for the decorations of the frame of the cast bar;</li>
     *     <li>the temperature readout stands above the shield with the flat belt (the shield rises above it there), without that shift;</li>
     *     <li>the roll charges stand above the flat belt while the medallion is in its right column (not in creative).</li>
     * </ul>
     */
    private static Rect standard(HudPart part, Map<HudPart, Rect> places, int width, int height, boolean skillRow, boolean creative, int w, int h,
            int shiftLeft, int shiftRight) {
        if (part == HudPart.TEMPERATURE && !skillRow && inBeltGroup(part)) {
            Rect belt = places.get(HudPart.BELT);
            return new Rect(belt.x() + Layout.BELT_WIDTH / 2 + Layout.TEMPERATURE_RIGHT - w, belt.bottom() - Layout.TEMPERATURE_BOTTOM_UP_FLAT - h,
                    w, h);
        }
        Rect r = attached(part, places.get(part.parent()), width, height, w, h, 0, 0);
        if (part == HudPart.ARTIFACTS) {
            return r.moved(-shiftLeft, 0);
        }
        if (part == HudPart.ROLL_CHARGES && !skillRow && !creative) {
            return r.moved(0, Layout.ROLLS_UP - Layout.ROLLS_UP_FLAT);
        }
        return part == HudPart.CLASS_RESOURCES ? r.moved(shiftRight, 0) : r;
    }

    /** At the dock point of the parent's place (the belt: on the middle of the bottom edge of the screen), moved by {@code dx, dy}. */
    private static Rect attached(HudPart part, Rect parent, int width, int height, int w, int h, int dx, int dy) {
        if (part.parent() == null) {
            return new Rect(part.dock().resolveX(width, w, part.baseX() + dx), part.dock().resolveY(height, h, part.baseY() + dy), w, h);
        }
        int x = parent.x() + part.dock().resolveX(parent.w(), 0, 0) + part.baseX() + dx;
        int y = parent.y() + part.dock().resolveY(parent.h(), 0, 0) + part.baseY() + dy;
        return new Rect(x, y, w, h);
    }

    /**
     * The place moved so that it lies on the screen. A screen narrower or lower than the place keeps its left or top edge at 0. Only
     * moves a place that leaves the screen, so nothing changes in a screen the HUD fits into.
     */
    public static Rect onScreen(Rect r, int width, int height) {
        int x = r.w() >= width ? 0 : Mth.clamp(r.x(), 0, width - r.w());
        int y = r.h() >= height ? 0 : Mth.clamp(r.y(), 0, height - r.h());
        return x == r.x() && y == r.y() ? r : new Rect(x, y, r.w(), r.h());
    }

    /** The place of a part; null for the effect blocks ({@link HudPart#floating()}). */
    public Rect place(HudPart part) {
        return places.get(part);
    }

    /** Where the part would be attached without deviation, at its parent as it is now. */
    public Rect defaultPlace(HudPart part) {
        return defaults.get(part);
    }

    /** The part is at its default place on its parent (also after being moved onto the screen). */
    public boolean atDefault(HudPart part) {
        return part.floating() ? placement(part).attached() && placement(part).x() == 0 && placement(part).y() == 0
                : places.get(part).equals(defaults.get(part));
    }

    /** Shown by the config (not hidden); creative mode and the like are the caller's business. */
    public static boolean shown(HudPart part) {
        return !placement(part).hidden();
    }

    /** The layout editor is open: hidden parts are drawn faded ({@link #ghost}), so they can be shown again. */
    private static volatile boolean editor;

    /** The layout editor opens (true) or closes. */
    public static void editor(boolean open) {
        editor = open;
    }

    public static boolean editor() {
        return editor;
    }

    /** Hidden in the layout, but drawn faded because the layout editor is open. Places and sizes count it as hidden all the same. */
    public static boolean ghost(HudPart part) {
        return editor && placement(part).hidden();
    }

    /** Drawn in this frame: shown, or hidden and drawn faded by the layout editor ({@link #ghost}). For drawing only, not for places. */
    public static boolean drawn(HudPart part) {
        return shown(part) || ghost(part);
    }

    /** The placement of the config; parts that may not be hidden never are. */
    public static Placement placement(HudPart part) {
        Placement p = HudscopeConfig.placement(part);
        return p.hidden() && !part.hideable() ? p.hidden(false) : p;
    }

    /** The part and all its parents up to the belt are attached (it moves with the belt). */
    public static boolean inBeltGroup(HudPart part) {
        for (HudPart p = part; p != null && p != HudPart.BELT; p = p.parent()) {
            if (!placement(p).attached()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Screen width the belt group (the belt and the shown parts attached to it) needs, with {@link #SIDE_MARGIN} free on both sides:
     * below it the HUD is drawn a GUI step smaller ({@code HudScale}). A belt on the middle of the bottom edge (attached, moved by x) needs
     * room on both sides for the side that reaches further: 332 + 2 x max(left reach - x, right reach + x); a detached belt only the
     * width of its group. Default layout: 332 + 2 x 69 + 4 = 474.
     */
    public static int groupWidth() {
        int left = 0;
        int right = HudPart.BELT.width();
        Map<HudPart, Integer> lefts = new EnumMap<>(HudPart.class);
        lefts.put(HudPart.BELT, 0);
        for (HudPart part : HudPart.values()) {
            if (part == HudPart.BELT || part.floating() || !inBeltGroup(part) || !shown(part)) {
                continue;
            }
            Integer parentLeft = lefts.get(part.parent());
            if (parentLeft == null) {
                continue;
            }
            Placement p = placement(part);
            int x = parentLeft + part.dock().resolveX(part.parent().width(), 0, 0) + part.baseX() + p.x();
            lefts.put(part, x);
            left = Math.min(left, x);
            right = Math.max(right, x + part.width());
        }
        Placement belt = placement(HudPart.BELT);
        if (belt.attached()) {
            int beltWidth = HudPart.BELT.width();
            int reach = Math.max(0, Math.max(-left - belt.x(), right - beltWidth + belt.x()));
            return beltWidth + 2 * reach + 2 * SIDE_MARGIN;
        }
        return right - left + 2 * SIDE_MARGIN;
    }

    // ------------------------------------------------------------------------------------------------ for the editor

    /** The placement that attaches the part to its parent with its place at {@code x, y} (screen, HUD pixels). */
    public Placement attachedAt(HudPart part, int x, int y) {
        Rect standard = defaults.get(part);
        return placement(part).attached(x - standard.x(), y - standard.y());
    }

    /**
     * The placement that detaches the part onto the screen anchor of the third its middle is in, with its place at {@code x, y}. Counts with
     * the width of the detached place (wider for the class resources), so a part detached where it is stays there.
     */
    public Placement detachedAt(HudPart part, int x, int y) {
        int w = part.width(false);
        int h = places.get(part).h();
        HudAnchor anchor = HudAnchor.nearest(x + w / 2, y + h / 2, width, height);
        return placement(part).detached(anchor, anchor.offsetX(x, width, w), anchor.offsetY(y, height, h));
    }
}
