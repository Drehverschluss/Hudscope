package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Layout;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The places of the movable HUD parts for one frame, from the placements of the config and the anchor tree ({@link HudPart}), in HUD
 * pixels. A part attached to its parent sits at its dock point + base offset + deviation; a detached one at its screen anchor + offset.
 * Then every place is moved so that it lies wholly on the screen (the config stays; a larger window shows it where it was). A child
 * hangs on the place of its parent after that move, so it stays with what is seen.
 * <p>
 * The default layout (every placement {@link Placement#DEFAULT}) gives exactly the places of layout variant A.
 * <p>
 * Parts may have a size ({@link Placement#scale()}, {@link HudSizes}). Then there are two places of a part: {@link #place} is the real one,
 * for everything that makes room for the HUD, and {@link #plain} the one without sizes, which the HUD is drawn at; {@link #in} draws a part
 * with the pose from there to its real place. Without sizes both are the same and there are no poses.
 *
 * @param width    screen width in HUD pixels
 * @param height   screen height in HUD pixels
 * @param skillRow the belt has the skill row
 * @param places   the real places
 * @param defaults where the parts would really be without deviation, at their parents as they are now
 * @param plains   the places without sizes
 * @param poses    from the places without sizes to the real ones; empty: no part has a size
 * @param scales   the sizes shown, with the ones of the parents; empty: no part has a size
 * @param homes    the default places of parts that make room for others there ({@link #keepsClear}, {@link SkillBars}), where they differ from
 *                 {@code defaults}
 */
public record HudLayout(int width, int height, boolean skillRow, Map<HudPart, Rect> places, Map<HudPart, Rect> defaults, Map<HudPart, Rect> plains,
        Map<HudPart, PartPose> poses, Map<HudPart, Double> scales, Map<HudPart, Rect> homes) {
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

    /**
     * @param hud        screen pixels per HUD pixel ({@code HudScale.hud})
     * @param creative   creative layout: no medallion, so the roll charges stay in the flat belt
     * @param shiftLeft  how far the artifacts (and with them the temperature readout) move left for the frame of the cast bar, while they
     *                   are attached to it ({@code Layout.artifactShift})
     * @param shiftRight the same for the class resources, to the right
     */
    public static HudLayout of(int width, int height, double hud, boolean skillRow, boolean creative, int shiftLeft, int shiftRight) {
        HudSizes sizes = sizes(width, height, hud, skillRow, creative, shiftLeft, shiftRight);
        return HudSizes.any() ? sizes.layout() : sizes.plain();
    }

    /** The places without sizes, and what the sizes make of them. */
    public static HudSizes sizes(int width, int height, double hud, boolean skillRow, boolean creative, int shiftLeft, int shiftRight) {
        Map<HudPart, Rect> places = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> raw = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> defaults = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> homes = new EnumMap<>(HudPart.class);
        for (HudPart part : HudPart.values()) {
            if (part.floating()) {
                continue;
            }
            Placement p = placement(part);
            int w = part.width(p);
            int h = part.height(p, skillRow);
            Rect standard = standard(part, places, width, height, skillRow, creative, w, h, shiftLeft, shiftRight);
            Rect place = p.attached() ? standard.moved(p.x(), p.y())
                    : new Rect(p.anchor().resolveX(width, w, p.x()), p.anchor().resolveY(height, h, p.y()), w, h);
            if (part.skillBar()) {
                Rect home = home(part, places.get(part.parent()), width, height, skillRow);
                homes.put(part, home);
                place = SkillBars.atHome(part) ? home : place;
            }
            defaults.put(part, standard);
            raw.put(part, place);
            places.put(part, onScreen(place, width, height));
        }
        HudLayout plain = new HudLayout(width, height, skillRow, places, defaults, places, Map.of(), Map.of(), homes);
        return new HudSizes(plain, raw, defaults, hud);
    }

    /** The row of a skill bar on the belt; its default place is the lowest one, from which a moved bar counts, whatever the other bar does. */
    private static Rect home(HudPart bar, Rect belt, int width, int height, boolean skillRow) {
        return attached(bar, belt, width, height, Layout.SKILL_BAR_LENGTH, Layout.SLOT_HEIGHT, 0, -SkillBars.raise(bar, skillRow));
    }

    /**
     * The artifacts, the temperature readout and the class resources at their standard places make room for the orbs and the effects
     * ({@code hud.CastLine}); one the player moved stays where it is, and so does the readout that hangs on moved artifacts.
     */
    public static boolean keepsClear(HudPart part) {
        Placement p = placement(part);
        boolean standard = (part == HudPart.ARTIFACTS || part == HudPart.TEMPERATURE || part == HudPart.CLASS_RESOURCES) && p.attached()
                && p.x() == 0 && p.y() == 0;
        return standard && (part != HudPart.TEMPERATURE || keepsClear(HudPart.ARTIFACTS));
    }

    /**
     * This layout with some parts moved.
     *
     * @param moves    how far (x, y), real HUD pixels
     * @param newHomes where they would be without deviation (the skill bars keep theirs)
     * @param hud      screen pixels per HUD pixel
     */
    public HudLayout moved(Map<HudPart, double[]> moves, Map<HudPart, Rect> newHomes, double hud) {
        Map<HudPart, PartPose> movedPoses = new EnumMap<>(poses);
        Map<HudPart, Rect> movedPlaces = new EnumMap<>(places);
        moves.forEach((part, by) -> {
            if (by[0] != 0 || by[1] != 0) {
                PartPose p = poses.get(part);
                PartPose pose = new PartPose(Math.rint((p.x() + by[0]) * hud) / hud, Math.rint((p.y() + by[1]) * hud) / hud, p.scale(), p.from());
                movedPoses.put(part, pose);
                movedPlaces.put(part, pose.real(p.from()));
            }
        });
        Map<HudPart, Rect> allHomes = new EnumMap<>(homes);
        allHomes.putAll(newHomes);
        return new HudLayout(width, height, skillRow, movedPlaces, defaults, plains, movedPoses, scales, allHomes);
    }

    /** The part whose place an attached part follows: its parent, for the temperature above the flat belt the belt; null: the screen. */
    static HudPart hangsOn(HudPart part, boolean skillRow) {
        return part == HudPart.TEMPERATURE && !skillRow && inBeltGroup(part) ? HudPart.BELT : part.parent();
    }

    /**
     * The default place of an attached part on its parent as it is now. Special cases while the part hangs on the belt (as before the
     * layout could be changed):
     * <ul>
     *     <li>the artifacts and the class resources move outwards for the decorations of the frame of the cast bar;</li>
     *     <li>the temperature readout stands above the shield with the flat belt (the shield rises above it there), without that shift;</li>
     *     <li>the cast bar stands above the skill bars at their default place ({@link SkillBars});</li>
     *     <li>an upright skill bar stands on the middle of the belt;</li>
     *     <li>the roll charges stand above the flat belt while the medallion is in its right column (not in creative).</li>
     * </ul>
     */
    private static Rect standard(HudPart part, Map<HudPart, Rect> places, int width, int height, boolean skillRow, boolean creative, int w, int h,
            int shiftLeft, int shiftRight) {
        if (part == HudPart.TEMPERATURE && hangsOn(part, skillRow) == HudPart.BELT) {
            Rect belt = places.get(HudPart.BELT);
            return new Rect(belt.x() + Layout.BELT_WIDTH / 2 + Layout.TEMPERATURE_RIGHT - w, belt.bottom() - Layout.TEMPERATURE_BOTTOM_UP_FLAT - h,
                    w, h);
        }
        Rect r = attached(part, places.get(part.parent()), width, height, w, h, 0, 0);
        if (part == HudPart.ARTIFACTS) {
            return r.moved(-shiftLeft, 0);
        }
        if (part == HudPart.CAST_BAR) {
            return r.moved(0, -SkillBars.raise(part, skillRow));
        }
        if (part.skillBar()) {
            return r.moved((part.width() - w) / 2, Layout.SLOT_HEIGHT - h);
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

    /** The place without sizes: where the part is drawn ({@link #in} brings it to its real place). */
    public Rect plain(HudPart part) {
        return plains.get(part);
    }

    /** A part has a size other than 1. */
    public boolean sized() {
        return !poses.isEmpty();
    }

    /** The size the part is shown in, with the ones of its parents. */
    public double scale(HudPart part) {
        return sized() ? scales.get(part) : 1;
    }

    /** Real HUD pixels of something drawn with a part at {@code drawn}. */
    public Rect real(HudPart part, Rect drawn) {
        return sized() ? poses.get(part).real(drawn) : drawn;
    }

    /** The real column of something drawn with a part, rounded. */
    public int realX(HudPart part, int drawnX) {
        return sized() ? (int) Math.round(poses.get(part).realX(drawnX)) : drawnX;
    }

    /** The column of the drawing of a part at a real one, rounded. */
    public int drawnX(HudPart part, int realX) {
        return sized() ? (int) Math.round(poses.get(part).drawnX(realX)) : realX;
    }

    /** Both parts can be drawn in one go: no sizes, or the same pose. */
    public boolean samePose(HudPart a, HudPart b) {
        return !sized() || poses.get(a).same(poses.get(b));
    }

    /** Draws something of a part at its real place. */
    public void in(GuiGraphics g, HudPart part, Runnable drawing) {
        within(g, null, part, drawing);
    }

    /** The same from within the drawing of {@code outer} (null: of none). */
    public void within(GuiGraphics g, HudPart outer, HudPart part, Runnable drawing) {
        if (!sized()) {
            drawing.run();
            return;
        }
        g.pose().pushPose();
        try {
            if (outer == null) {
                poses.get(part).apply(g.pose());
            } else {
                poses.get(part).applyWithin(g.pose(), poses.get(outer));
            }
            drawing.run();
        } finally {
            g.pose().popPose();
        }
    }

    /** Where the part would be attached without deviation, at its parent as it is now. */
    public Rect defaultPlace(HudPart part) {
        return defaults.get(part);
    }

    /** Where the part goes when it is attached without deviation: its default place, or beside it if it makes room there. */
    public Rect home(HudPart part) {
        return homes.getOrDefault(part, defaults.get(part));
    }

    /** The part is at its default place on its parent (also after being moved onto the screen). */
    public boolean atDefault(HudPart part) {
        if (part.skillBar()) {
            return SkillBars.atHome(part);
        }
        return homes.containsKey(part) && keepsClear(part) || part.floating() ? placement(part).attached() && placement(part).x() == 0 && placement(part).y() == 0
                : places.get(part).equals(defaults.get(part));
    }

    /** Shown by the config (not hidden, and something in an automatic skill bar); creative mode and the like are the caller's business. */
    public static boolean shown(HudPart part) {
        Placement p = placement(part);
        return !p.hidden() && exists(part) && (!p.auto() || SkillBars.filled(part));
    }

    /** The skill bars 2 and 3 can be switched off altogether ({@link SkillBars#available}); then the layout editor has none either. */
    public static boolean exists(HudPart part) {
        return !part.skillBar() || SkillBars.available();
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

    /** Not shown, but drawn faded because the layout editor is open. Places and sizes count it as hidden all the same. */
    public static boolean ghost(HudPart part) {
        return editor && exists(part) && !shown(part);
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
            if (part.skillBar()) {
                x += (part.width() - part.width(p)) / 2;
            }
            lefts.put(part, x);
            left = Math.min(left, x);
            right = Math.max(right, x + part.width(p));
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
        HudPart on = hangsOn(part, skillRow);
        double pixel = on != null ? scale(on) : 1;
        return placement(part).attached((int) Math.round((x - standard.x()) / pixel), (int) Math.round((y - standard.y()) / pixel));
    }

    /**
     * The placement that detaches the part onto the screen anchor of the third its middle is in, with its place at {@code x, y}. Counts with
     * the width of the detached place (wider for the class resources), so a part detached where it is stays there.
     */
    public Placement detachedAt(HudPart part, int x, int y) {
        int plain = part.width(placement(part).detached(HudAnchor.TOP_LEFT, 0, 0));
        int w = sized() ? Mth.ceil(plain * scale(part) - 1e-6) : plain;
        int h = places.get(part).h();
        HudAnchor anchor = HudAnchor.nearest(x + w / 2, y + h / 2, width, height);
        return placement(part).detached(anchor, anchor.offsetX(x, width, w), anchor.offsetY(y, height, h));
    }
}
