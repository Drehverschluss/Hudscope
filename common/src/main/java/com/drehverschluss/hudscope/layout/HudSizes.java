package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.layout.HudLayout.Rect;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The real places of the parts from the ones without sizes ({@link Placement#scale()}):
 * <ul>
 *     <li>An attached part grows with its parent, its own size comes on top; a detached one only has its own.</li>
 *     <li>A part grows away from where it hangs ({@link HudPart#pivotX()}), a detached one away from its screen anchor.</li>
 *     <li>The parts that hang together (the belt with everything attached to it, or a detached part with what is attached to it) have to
 *     fit on the screen. If they do not, everything larger than 1 is shown smaller, all by the same share, until they do; nothing gets
 *     smaller than 1 for that ({@link HudScale} already made the HUD without sizes fit). The config keeps the size the player wants. If
 *     the player went beyond that limit with one of them ({@link Placement#overflow()}), they stay as large as they are and may stick
 *     out.</li>
 * </ul>
 * What stands on the skill bars above the belt ({@link SkillBars}) goes up or down with their sizes.
 * <p>
 * Places are on whole screen pixels, and a size that gives whole screen pixels per HUD pixel is taken exactly, so it is sharp.
 */
public final class HudSizes {
    private static final double EPSILON = 1e-6;
    /** So close to a whole number of screen pixels per HUD pixel a size means exactly that (thirds have six digits in the config). */
    private static final double EXACT = 1e-3;
    /** A size cut to the screen goes down to a sharp one if it is that close. */
    private static final double SHARP = 0.02;
    private static final int STEPS = 20;

    private record Box(double x, double y, double w, double h, double scale) {}

    private final HudLayout plain;
    /** The places without sizes before they were moved onto the screen. */
    private final Map<HudPart, Rect> raw;
    private final Map<HudPart, Rect> standards;
    /** Screen pixels per HUD pixel. */
    private final double hud;
    /** The size of each part on its own. */
    private final Map<HudPart, Double> own = new EnumMap<>(HudPart.class);

    HudSizes(HudLayout plain, Map<HudPart, Rect> raw, Map<HudPart, Rect> standards, double hud) {
        this.plain = plain;
        this.raw = raw;
        this.standards = standards;
        this.hud = hud;
        for (HudPart part : HudPart.values()) {
            own.put(part, HudLayout.placement(part).scale());
        }
    }

    /** The layout without sizes. */
    HudLayout plain() {
        return plain;
    }

    // ------------------------------------------------------------------------------------------------ for the layout editor

    /** Starts from the sizes this layout shows, which can be smaller than the ones the player wants. */
    public HudSizes from(HudLayout shown) {
        for (HudPart part : HudPart.values()) {
            own.put(part, shownOwn(shown, part));
        }
        return this;
    }

    /** The size a part shows on its own: without the ones of its parents. */
    public static double shownOwn(HudLayout shown, HudPart part) {
        boolean attached = part.parent() != null && HudLayout.placement(part).attached();
        double size = attached ? shown.scale(part) / shown.scale(part.parent()) : shown.scale(part);
        double wanted = HudLayout.placement(part).scale();
        return Math.abs(size - wanted) < EXACT ? wanted : size;
    }

    /** The other parts that hang together with this one, so they share the room on the screen. */
    public static boolean together(HudPart part, HudPart other) {
        return root(part) == root(other);
    }

    /** The part and everything it hangs together with fit on the screen if the part has this size. The effects always find a place. */
    public boolean fits(HudPart part, double size) {
        double before = own.put(part, size);
        boolean fits = part.floating() || groupFits(root(part), 1);
        own.put(part, before);
        return fits;
    }

    /** The largest size of its own the part can have so that everything still fits; a sharp one if there is one right below it. */
    public double largest(HudPart part) {
        if (fits(part, Placement.MAX_SCALE)) {
            return Placement.MAX_SCALE;
        }
        double low = Placement.MIN_SCALE;
        double high = Placement.MAX_SCALE;
        for (int i = 0; i < STEPS; i++) {
            double middle = (low + high) / 2;
            if (fits(part, middle)) {
                low = middle;
            } else {
                high = middle;
            }
        }
        double pixel = hud * parentScale(part);
        double sharp = Math.floor(low * pixel + EPSILON) / pixel;
        return sharp >= Placement.MIN_SCALE && low - sharp < SHARP ? sharp : Math.floor(low * 1e4) / 1e4;
    }

    /** The sizes of its own between the smallest and the largest one with whole screen pixels per HUD pixel. */
    public List<Double> sharp(HudPart part) {
        List<Double> sizes = new ArrayList<>();
        double pixel = hud * parentScale(part);
        for (int n = (int) Math.ceil(Placement.MIN_SCALE * pixel - EPSILON); n <= Placement.MAX_SCALE * pixel + EPSILON; n++) {
            if (n > 0) {
                sizes.add(n / pixel);
            }
        }
        return sizes;
    }

    private double parentScale(HudPart part) {
        double size = 1;
        for (HudPart p = part; p.parent() != null && HudLayout.placement(p).attached(); p = p.parent()) {
            size *= own.get(p.parent());
        }
        return size;
    }

    // ------------------------------------------------------------------------------------------------ places

    /** A part has a size of its own. */
    static boolean any() {
        for (HudPart part : HudPart.values()) {
            if (HudLayout.placement(part).scale() != 1) {
                return true;
            }
        }
        return false;
    }

    HudLayout layout() {
        Map<HudPart, Double> scales = new EnumMap<>(HudPart.class);
        Map<HudPart, Double> shares = new EnumMap<>(HudPart.class);
        Map<HudPart, Boolean> free = new EnumMap<>(HudPart.class);
        for (HudPart part : HudPart.values()) {
            if (root(part) == part) {
                boolean overflow = overflow(part);
                free.put(part, overflow);
                shares.put(part, overflow ? 1.0 : share(part));
            }
        }
        for (HudPart part : HudPart.values()) {
            scales.put(part, scale(part, shares.get(root(part)), scales));
        }
        Map<HudPart, PartPose> poses = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> places = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> defaults = new EnumMap<>(HudPart.class);
        Map<HudPart, Rect> homes = new EnumMap<>(HudPart.class);
        Map<HudPart, Box> boxes = new EnumMap<>(HudPart.class);
        for (HudPart part : HudPart.values()) {
            if (part.floating()) {
                continue;
            }
            // what makes room for others at its standard place comes onto the screen with that
            boolean mayOverflow = free.get(root(part)) || HudLayout.keepsClear(part);
            double lift = lift(part, scales);
            Box box = kept(part, box(part, raw.get(part), scales.get(part), boxes, HudLayout.placement(part), standsOnBars(part) ? lift : 0), mayOverflow);
            boxes.put(part, box);
            PartPose pose = new PartPose(box.x, box.y, box.scale, plain.place(part));
            poses.put(part, pose);
            places.put(part, pose.real(plain.place(part)));
            if (part.skillBar()) {
                Rect row = plain.home(part);
                Box home = snapped(box(part, row, scales.get(part), boxes, Placement.DEFAULT, lift));
                homes.put(part, new PartPose(home.x, home.y, home.scale, row).real(row));
            }
            Box standard = snapped(box(part, standards.get(part), scales.get(part), boxes, Placement.DEFAULT, part.skillBar() ? 0 : lift));
            defaults.put(part, new PartPose(standard.x, standard.y, standard.scale, standards.get(part)).real(standards.get(part)));
        }
        return new HudLayout(plain.width(), plain.height(), plain.skillRow(), places, defaults, plain.places(), poses, scales, homes);
    }

    /** The cast bar while it is attached, and a skill bar at its default place. */
    private static boolean standsOnBars(HudPart part) {
        return part.skillBar() ? SkillBars.atHome(part) : HudLayout.placement(part).attached();
    }

    /** How much more room the sizes of the skill bars below the part need than the rows without sizes, in pixels of the belt (the gap of a row stays). */
    private double lift(HudPart part, Map<HudPart, Double> sizes) {
        if (!part.skillBar() && part != HudPart.CAST_BAR) {
            return 0;
        }
        double lift = 0;
        for (HudPart bar : SkillBars.below(part, plain.skillRow())) {
            lift += Layout.SLOT_HEIGHT * (sizes.get(bar) / sizes.get(HudPart.BELT) - 1);
        }
        return lift;
    }

    /** The part the others hang on: the belt, or a detached part. */
    private static HudPart root(HudPart part) {
        HudPart p = part;
        while (p.parent() != null && HudLayout.placement(p).attached()) {
            p = p.parent();
        }
        return p;
    }

    private static boolean overflow(HudPart root) {
        for (HudPart part : HudPart.values()) {
            if (HudLayout.placement(part).overflow() && root(part) == root) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param share how much of what a part is larger than 1 is shown (1: all of it)
     * @param known the sizes of the parts before it
     */
    private double scale(HudPart part, double share, Map<HudPart, Double> known) {
        Placement p = HudLayout.placement(part);
        double wanted = own.get(part);
        double size = wanted > 1 ? 1 + share * (wanted - 1) : wanted;
        double total = part.parent() != null && p.attached() ? size * known.get(part.parent()) : size;
        double pixels = total * hud;
        return Math.abs(pixels - Math.rint(pixels)) < EXACT ? Math.rint(pixels) / hud : total;
    }

    /** The largest share the group of this part fits on the screen with. */
    private double share(HudPart root) {
        boolean larger = false;
        for (HudPart part : HudPart.values()) {
            larger |= !part.floating() && root(part) == root && own.get(part) > 1;
        }
        if (!larger || groupFits(root, 1)) {
            return 1;
        }
        if (!groupFits(root, 0)) {
            return 0;
        }
        double low = 0;
        double high = 1;
        for (int i = 0; i < STEPS; i++) {
            double middle = (low + high) / 2;
            if (groupFits(root, middle)) {
                low = middle;
            } else {
                high = middle;
            }
        }
        double wanted = own.get(root);
        if (wanted > 1) {
            double size = 1 + low * (wanted - 1);
            double sharp = Math.floor(size * hud + EPSILON) / hud;
            if (sharp >= 1 && size - sharp < SHARP) {
                return (sharp - 1) / (wanted - 1);
            }
        }
        return low;
    }

    private boolean groupFits(HudPart root, double share) {
        Map<HudPart, Double> sizes = new EnumMap<>(HudPart.class);
        Map<HudPart, Box> boxes = new EnumMap<>(HudPart.class);
        double left = Double.MAX_VALUE;
        double top = Double.MAX_VALUE;
        double right = -Double.MAX_VALUE;
        double bottom = -Double.MAX_VALUE;
        for (HudPart part : HudPart.values()) {
            if (!part.floating() && root(part) == root) {
                sizes.put(part, scale(part, share, sizes));
            }
        }
        for (HudPart part : sizes.keySet()) {
            Box box = box(part, raw.get(part), sizes.get(part), boxes, HudLayout.placement(part), standsOnBars(part) ? lift(part, sizes) : 0);
            boxes.put(part, box);
            if (HudLayout.shown(part) && !HudLayout.keepsClear(part)) {
                left = Math.min(left, box.x);
                top = Math.min(top, box.y);
                right = Math.max(right, box.x + box.w);
                bottom = Math.max(bottom, box.y + box.h);
            }
        }
        if (root.parent() == null && HudLayout.placement(root).attached()) {
            // the belt stays in the middle, so there has to be room on both sides
            int margin = HudLayout.SIDE_MARGIN;
            return left >= margin - EPSILON && right <= plain.width() - margin + EPSILON && top >= -EPSILON;
        }
        return right - left <= plain.width() + EPSILON && bottom - top <= plain.height() + EPSILON;
    }

    /** The real place of a part; {@code place} is the one without sizes, {@code boxes} has the parts before it; attached it is {@link #lift lifted}. */
    private Box box(HudPart part, Rect place, double s, Map<HudPart, Box> boxes, Placement p, double lift) {
        double w = place.w() * s;
        double h = place.h() * s;
        if (!p.attached()) {
            return new Box(p.anchor().resolveX(plain.width(), (int) Math.ceil(w - EPSILON), p.x()),
                    p.anchor().resolveY(plain.height(), (int) Math.ceil(h - EPSILON), p.y()), w, h, s);
        }
        double pivotX = part.pivotX() * place.w();
        double pivotY = part.pivotY() * place.h();
        HudPart on = HudLayout.hangsOn(part, plain.skillRow());
        Box parent = on != null ? boxes.get(on) : null;
        if (parent == null) {
            return new Box(place.x() + pivotX * (1 - s), place.y() + pivotY * (1 - s), w, h, s);
        }
        Rect from = plain.place(on);
        return new Box(parent.x + parent.scale * (place.x() - from.x() + pivotX) - s * pivotX,
                parent.y + parent.scale * (place.y() - from.y() + pivotY - lift) - s * pivotY, w, h, s);
    }

    /** On the screen, as {@link HudLayout#onScreen}, and on whole screen pixels. What may stick out stays where its size puts it. */
    private Box kept(HudPart part, Box b, boolean overflow) {
        double x = b.x;
        double y = b.y;
        if (!overflow) {
            x = b.w >= plain.width() ? 0 : Math.clamp(x, 0, plain.width() - b.w);
            y = b.h >= plain.height() ? 0 : Math.clamp(y, 0, plain.height() - b.h);
        } else if (root(part) == part) {
            x = b.w >= plain.width() ? (plain.width() - b.w) / 2 : Math.clamp(x, 0, plain.width() - b.w);
            y = b.h >= plain.height() ? plain.height() - b.h : Math.clamp(y, 0, plain.height() - b.h);
        }
        return snapped(new Box(x, y, b.w, b.h, b.scale));
    }

    private Box snapped(Box b) {
        return new Box(Math.rint(b.x * hud) / hud, Math.rint(b.y * hud) / hud, b.w, b.h, b.scale);
    }
}
