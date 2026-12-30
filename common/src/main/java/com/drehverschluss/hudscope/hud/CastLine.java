package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.belt.RollRenderer;
import com.drehverschluss.hudscope.hud.effect.EffectBlock;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.PartPose;
import com.drehverschluss.hudscope.state.EditorSamples;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The artifacts and the temperature readout left of the cast bar and the class resources right of it while parts have sizes: a larger cast
 * bar pushes them outwards. At their standard places they never lie on an orb or on the effects: they only go as far out as the orb lets
 * them, and if there is not enough room beside the cast bar then, they stand above it. Where the player moved one of them it stays.
 * Without sizes nothing changes here.
 */
final class CastLine {
    /** Free pixels between the cast bar and what stands above it. */
    private static final int ABOVE_GAP = 2;
    private static final int MAX_RAISES = 4;
    /** Rounding to whole screen pixels is no overlap. */
    private static final double TOLERANCE = 1;

    /** A real place, HUD pixels. */
    private record Span(double left, double top, double right, double bottom) {
        Span moved(double dx, double dy) {
            return new Span(left + dx, top + dy, right + dx, bottom + dy);
        }

        Span with(Span other) {
            return new Span(Math.min(left, other.left), Math.min(top, other.top), Math.max(right, other.right), Math.max(bottom, other.bottom));
        }

        /** Only this much of it from its left end on. */
        Span leftmost(double width) {
            return new Span(left, top, left + width, bottom);
        }

        /** Seen from the other side of the screen. */
        Span mirrored(double width) {
            return new Span(width - right, top, width - left, bottom);
        }
    }

    private record Move(double x, double y) {
        private static final Move NONE = new Move(0, 0);
    }

    /**
     * One side of the cast bar, always seen as the left one (the right one {@link Span#mirrored}).
     *
     * @param near  what is in the way on this side
     * @param far   what is on the other side: only in the way of large ones above the cast bar
     * @param start the end of the cast bar on this side
     * @param limit how far something beside the cast bar may reach
     */
    private record Side(List<Span> near, List<Span> far, double start, double limit) {
        Side with(Span more) {
            List<Span> all = new ArrayList<>(near);
            all.add(more);
            return new Side(all, far, start, limit);
        }
    }

    private final Layout l;
    private final HudLayout parts;
    /** On the left side of the cast bar. */
    private final List<Span> obstacles = new ArrayList<>();
    /** On its right side. */
    private final List<Span> rightObstacles = new ArrayList<>();
    private final Span artifacts;
    private final Span temperature;
    private final Span resources;
    /** The ones on the right side as the class resources see them. */
    private final List<Span> besideResources = new ArrayList<>();

    /** @param rolls width of the key for rolling if the roll charges stand on the line of the cast bar, else -1 */
    private CastLine(Layout l, HudScale scale, int temperatureWidth, int resourcesWidth, int rolls) {
        this.l = l;
        this.parts = l.parts();
        HudLayout.Rect a = parts.plain(HudPart.ARTIFACTS);
        HudLayout.Rect t = parts.plain(HudPart.TEMPERATURE);
        artifacts = natural(HudPart.ARTIFACTS, a.w());
        temperature = natural(HudPart.TEMPERATURE, Math.max(t.w(), temperatureWidth));
        HudLayout.Rect c = parts.plain(HudPart.CLASS_RESOURCES);
        // they start at the left end of their place
        resources = natural(HudPart.CLASS_RESOURCES, c.w()).leftmost(resourcesWidth * parts.scale(HudPart.CLASS_RESOURCES));
        // what already lies on the frame of an orb without sizes (a wide readout at its round corner) may do so with them
        int right = c.x() + resourcesWidth;
        int left = Math.min(a.x(), t.right() - Math.max(t.w(), temperatureWidth));
        for (HudPart orb : new HudPart[] {HudPart.LEFT_ORB, HudPart.RIGHT_ORB}) {
            HudLayout.Rect r = parts.plain(orb);
            if (l.creative()) {
                continue;
            }
            PartPose pose = parts.poses().get(orb);
            boolean mirrored = orb == HudPart.RIGHT_ORB;
            if (r.x() < left) {
                int beyond = mirrored ? l.orb().left() : l.orb().right();
                obstacles.add(new Span(pose.realX(r.x()), pose.realY(r.y() - l.orb().up()), pose.realX(Math.min(r.right() + beyond, left)), pose.realY(r.bottom())));
            } else {
                int beyond = mirrored ? l.orb().right() : l.orb().left();
                Span o = new Span(pose.realX(r.x() - beyond), pose.realY(r.y() - l.orb().up()), pose.realX(r.right()), pose.realY(r.bottom()));
                rightObstacles.add(o);
                if (right < r.right()) {
                    besideResources.add(new Span(pose.realX(Math.max(r.x() - beyond, right)), o.top, o.right, o.bottom));
                }
            }
        }
        for (boolean good : new boolean[] {true, false}) {
            EffectBlock block = EffectBlock.of(good, scale, l);
            HudLayout.Rect r = block != null ? block.reserved() : null;
            if (r != null) {
                Span o = new Span(r.x(), r.y(), r.right(), r.bottom());
                if (r.x() + r.w() / 2 < l.castbarMiddle()) {
                    obstacles.add(o);
                } else {
                    rightObstacles.add(o);
                    besideResources.add(o);
                }
            }
        }
        if (rolls >= 0) {
            HudLayout.Rect r = parts.place(HudPart.ROLL_CHARGES);
            besideResources.add(new Span(parts.realX(HudPart.ROLL_CHARGES, l.rollX(0) - rolls - 2), r.y(), r.right(), r.bottom()));
        }
    }

    /** The layout with all of them out of the way. */
    static HudLayout clear(Layout l, HudScale scale) {
        HudState s = StateCollector.latest();
        int width = s != null ? TemperatureRenderer.drawnWidth(s) : 0;
        boolean readout = width > 0;
        boolean items = HudLayout.drawn(HudPart.ARTIFACTS) && (HudLayout.editor() || EditorSamples.missing(HudPart.ARTIFACTS) == null
                || l.attackAbove(EditorSamples.missing(HudPart.ROLL_CHARGES) == null));
        boolean classes = HudLayout.drawn(HudPart.CLASS_RESOURCES) && (HudLayout.editor() || EditorSamples.missing(HudPart.CLASS_RESOURCES) == null);
        CastLine line = new CastLine(l, scale, width, ResourceRenderer.drawnWidth(l, s), s != null && l.rollsOnCastbarLine(s.roll().present())
                ? RollRenderer.keyWidth(s.roll()) : -1);
        Map<HudPart, Move> now = line.solve(items && HudLayout.keepsClear(HudPart.ARTIFACTS), readout && HudLayout.keepsClear(HudPart.TEMPERATURE),
                classes && HudLayout.keepsClear(HudPart.CLASS_RESOURCES));
        Map<HudPart, Move> home = line.solve(true, true, true);
        Map<HudPart, double[]> moves = new EnumMap<>(HudPart.class);
        Map<HudPart, HudLayout.Rect> homes = new EnumMap<>(HudPart.class);
        for (HudPart part : new HudPart[] {HudPart.ARTIFACTS, HudPart.TEMPERATURE, HudPart.CLASS_RESOURCES}) {
            boolean clear = HudLayout.keepsClear(part);
            Move m = clear ? now.get(part) : home.get(part);
            if (clear) {
                moves.put(part, new double[] {m.x, m.y});
            }
            homes.put(part, l.parts().defaultPlace(part).moved((int) Math.round(m.x), (int) Math.round(m.y)));
        }
        return l.parts().moved(moves, homes, scale.hud());
    }

    /** Where the part is without making room, with what it draws ({@code width}, to the left of its right edge). */
    private Span natural(HudPart part, int width) {
        PartPose pose = parts.poses().get(part);
        HudLayout.Rect r = parts.plain(part);
        if (HudLayout.keepsClear(part)) {
            return new Span(pose.realX(r.right() - width), pose.realY(r.y()), pose.realX(r.right()), pose.realY(r.bottom()));
        }
        HudLayout.Rect d = parts.defaultPlace(part);
        return new Span(d.right() - width * pose.scale(), d.y(), d.right(), d.bottom());
    }

    /** How far they have to move; one that is not there (or that the player moved) takes no room. */
    private Map<HudPart, Move> solve(boolean items, boolean readout, boolean classes) {
        HudLayout.Rect bar = parts.plain(HudPart.CAST_BAR);
        PartPose pose = parts.poses().get(HudPart.CAST_BAR);
        Side left = new Side(obstacles, rightObstacles, pose.realX(bar.x()), pose.realX(bar.x() - l.artifactShift()) - 1);
        Move a = Move.NONE;
        Move t = Move.NONE;
        if (l.skillRow()) {
            // both on the line of the cast bar: they move together
            if (items || readout) {
                a = beside(items && readout ? artifacts.with(temperature) : items ? artifacts : temperature, left);
                t = a;
            }
        } else {
            // the readout stands above the shield of the flat belt
            if (readout) {
                t = beside(temperature, left);
            }
            if (items) {
                a = beside(artifacts, readout ? left.with(temperature.moved(t.x, t.y)) : left);
            }
        }
        Move c = Move.NONE;
        if (classes) {
            Move m = beside(resources.mirrored(parts.width()), right(bar, pose, items ? artifacts.moved(a.x, a.y) : null,
                    readout ? temperature.moved(t.x, t.y) : null));
            c = m == Move.NONE ? m : new Move(-m.x, m.y);
        }
        return Map.of(HudPart.ARTIFACTS, a, HudPart.TEMPERATURE, t, HudPart.CLASS_RESOURCES, c);
    }

    /** The right side of the cast bar for the class resources; the artifacts and the readout have their places already (null: not there). */
    private Side right(HudLayout.Rect bar, PartPose pose, Span items, Span readout) {
        double width = parts.width();
        List<Span> near = new ArrayList<>();
        for (Span o : besideResources) {
            near.add(o.mirrored(width));
        }
        List<Span> far = new ArrayList<>();
        Stream.concat(obstacles.stream(), Stream.of(items, readout)).forEach(o -> {
            if (o != null) {
                far.add(o.mirrored(width));
            }
        });
        return new Side(near, far, width - pose.realX(bar.right()), width - pose.realX(bar.right() + l.resourceShift()) - 1);
    }

    /** To the right until nothing is in the way; if it would run into the cast bar, above that, from its left end on. */
    private Move beside(Span span, Side side) {
        double right = outOf(span, side.near);
        HudLayout.Rect bar = parts.plain(HudPart.CAST_BAR);
        PartPose pose = parts.poses().get(HudPart.CAST_BAR);
        double top = pose.realY(bar.y() - l.castbar().up());
        boolean onItsHeight = span.bottom > top && span.top < pose.realY(bar.bottom());
        // large artifacts above the cast bar can reach over to the other side
        boolean free = span.right + right <= roomTo(span.moved(right, 0), side.far) + TOLERANCE;
        if (free && (!onItsHeight || span.right + right <= side.limit)) {
            return right == 0 ? Move.NONE : new Move(right, 0);
        }
        double up = top - ABOVE_GAP - span.bottom;
        Move move = above(span, side, up);
        // very large ones do not fit between the orbs either: above what is in the way
        for (int i = 0; i < MAX_RAISES && span.right + move.x > roomTo(span.moved(0, move.y), side.far) + TOLERANCE; i++) {
            Span there = span.moved(move.x, move.y);
            double lowest = Stream.concat(side.near.stream(), side.far.stream()).filter(o -> o.top < there.bottom && o.bottom > there.top)
                    .mapToDouble(Span::top).max().orElse(there.top);
            move = above(span, side, lowest - ABOVE_GAP - span.bottom);
        }
        return move;
    }

    /** Raised by {@code up}, starting at the end of the cast bar or further left if there is something to the right, but right of what is to the left. */
    private Move above(Span span, Side side, double up) {
        double start = Math.min(side.start, roomTo(span.moved(0, up), side.far) - (span.right - span.left)) - span.left;
        return new Move(start + outOf(span.moved(start, up), side.near), up);
    }

    /** Where the room ends to the right on the height of the span. */
    private double roomTo(Span span, List<Span> far) {
        double end = parts.width();
        for (Span o : far) {
            if (o.top < span.bottom && o.bottom > span.top) {
                end = Math.min(end, o.left);
            }
        }
        return end;
    }

    /** How far to the right the span has to go so nothing on its height is on it or left of the screen. */
    private static double outOf(Span span, List<Span> others) {
        double right = Math.max(0, -span.left);
        for (Span o : others) {
            if (o.top < span.bottom && o.bottom > span.top) {
                right = Math.max(right, o.right - span.left);
            }
        }
        return right <= TOLERANCE ? 0 : right;
    }
}
