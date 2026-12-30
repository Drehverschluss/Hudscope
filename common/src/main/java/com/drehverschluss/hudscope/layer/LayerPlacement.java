package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.layout.HudAnchor;

/**
 * What the player changed about a HUD layer of the game or another mod (config {@code layers.layout}). Nothing is stored for the others, and
 * Hudscope leaves those alone.
 *
 * @param anchor corner, edge or middle of the screen the layer was put at; null: it stays where its mod draws it
 * @param x      from there to the same point of the layer, GUI pixels, positive to the right
 * @param y      the same downwards
 * @param scale  the size on top of the one its mod draws
 * @param hidden not drawn
 * @param origin where its mod draws that point; null while nobody has seen the layer, it is filled in as soon as it shows up
 */
public record LayerPlacement(HudAnchor anchor, double x, double y, double scale, boolean hidden, Origin origin) {
    /** Nothing changed. */
    public static final LayerPlacement NONE = new LayerPlacement(null, 0, 0, 1, false, null);
    /** Less than what the rounding of the origin leaves on a wide screen. */
    private static final double SAME = 0.2;

    /**
     * The point of the original: the share of the screen it hangs on and the GUI pixels from there.
     *
     * @param leftHeight  heights of the bars of the game the layer has to see so it stays there; null: it does not follow them
     */
    public record Origin(double shareX, double dx, double shareY, double dy, Integer leftHeight, Integer rightHeight) {}

    /** First scaled, then moved by (x, y) GUI pixels. */
    public record Shift(double x, double y, double scale) {
        public LayerBox apply(LayerBox b) {
            return new LayerBox(b.left() * scale + x, b.top() * scale + y, b.right() * scale + x, b.bottom() * scale + y);
        }

        public LayerBox undo(LayerBox b) {
            return new LayerBox((b.left() - x) / scale, (b.top() - y) / scale, (b.right() - x) / scale, (b.bottom() - y) / scale);
        }

        public Shift by(double dx, double dy) {
            return new Shift(x + dx, y + dy, scale);
        }
    }

    public boolean isNone() {
        return equals(NONE);
    }

    /** Has a place or a size of its own. */
    public boolean moved() {
        return anchor != null;
    }

    /** Nobody knows yet where its mod draws it. */
    public boolean pending() {
        return anchor != null && origin == null;
    }

    public LayerPlacement hidden(boolean hide) {
        return new LayerPlacement(anchor, x, y, scale, hide, origin);
    }

    /**
     * How to draw it on a screen of this size, on whole screen pixels; null: as its mod does.
     *
     * @param gui screen pixels per GUI pixel
     */
    public Shift shift(int width, int height, double gui) {
        if (anchor == null || origin == null) {
            return null;
        }
        double fromX = origin.shareX * width + origin.dx;
        double fromY = origin.shareY * height + origin.dy;
        return new Shift(Math.round((anchor.shareX() * width + x - fromX * scale) * gui) / gui,
                Math.round((anchor.shareY() * height + y - fromY * scale) * gui) / gui, scale);
    }

    /** The box it is drawn in; while it is pending the one it will have if it is as large as {@code spot}. */
    public LayerBox placed(LayerSpot spot, int width, int height) {
        LayerBox original = spot.on(width, height);
        if (anchor == null) {
            return original;
        }
        double w = original.width() * scale;
        double h = original.height() * scale;
        if (origin == null) {
            double left = anchor.shareX() * width + x - anchor.shareX() * w;
            double top = anchor.shareY() * height + y - anchor.shareY() * h;
            return new LayerBox(left, top, left + w, top + h);
        }
        return shift(width, height, 1e6).apply(original);
    }

    /** With the upper left corner of its box here, at the corner, edge or middle of the screen that is closest. */
    public LayerPlacement at(LayerSpot spot, boolean seen, double left, double top, int width, int height) {
        LayerBox original = spot.on(width, height);
        double w = original.width() * scale;
        double h = original.height() * scale;
        HudAnchor near = HudAnchor.nearest((int) Math.floor(left + w / 2), (int) Math.floor(top + h / 2), width, height);
        return new LayerPlacement(near, round(left + near.shareX() * w - near.shareX() * width), round(top + near.shareY() * h - near.shareY() * height),
                scale, hidden, seen ? origin(spot, near) : null);
    }

    /** In this size; the point it is anchored at stays where it is. */
    public LayerPlacement sized(LayerSpot spot, boolean seen, double size, int width, int height) {
        LayerPlacement p = this;
        if (anchor == null) {
            LayerBox now = spot.on(width, height);
            p = at(spot, seen, now.left(), now.top(), width, height);
        }
        return new LayerPlacement(p.anchor, p.x, p.y, size, hidden, p.origin);
    }

    /** Where its mod draws it, in the size it has. */
    public LayerPlacement home(LayerSpot spot, boolean seen, int width, int height) {
        return new LayerPlacement(null, 0, 0, 1, hidden, null).sized(spot, seen, scale, width, height).tidy(spot, width, height);
    }

    /** Now somebody has seen it. */
    public LayerPlacement settled(LayerSpot spot) {
        return pending() ? new LayerPlacement(anchor, x, y, scale, hidden, origin(spot, anchor)) : this;
    }

    /** Without a place of its own if that is the one of the original anyway. */
    public LayerPlacement tidy(LayerSpot spot, int width, int height) {
        if (anchor == null || origin == null || scale != 1) {
            return this;
        }
        Shift s = shift(width, height, 1e6);
        return Math.abs(s.x) < SAME && Math.abs(s.y) < SAME ? new LayerPlacement(null, 0, 0, 1, hidden, null) : this;
    }

    private static Origin origin(LayerSpot spot, HudAnchor anchor) {
        LayerBox b = spot.box();
        return new Origin(round(spot.shareX(), 1e4), round(b.left() + anchor.shareX() * b.width()), round(spot.shareY(), 1e4),
                round(b.top() + anchor.shareY() * b.height()), spot.followsBars() ? spot.leftHeight() : null, spot.followsBars() ? spot.rightHeight() : null);
    }

    /**
     * How far a drawn box has to go back onto the screen: only as far as it sticks out further than its mod lets it, and never so far that it
     * leaves the screen at the other side.
     *
     * @return {x, y}
     */
    public static double[] keepIn(LayerBox drawn, LayerBox original, int width, int height) {
        return new double[] {
            back(drawn.left(), drawn.right(), Math.min(0, original.left()), Math.max(width, original.right())),
            back(drawn.top(), drawn.bottom(), Math.min(0, original.top()), Math.max(height, original.bottom()))};
    }

    private static double back(double start, double end, double min, double max) {
        if (end - start > max - min) {
            // too large for the screen: its start counts
            return min - start;
        }
        return start < min ? min - start : end > max ? max - end : 0;
    }

    private static double round(double v) {
        return round(v, 100);
    }

    private static double round(double v, double steps) {
        return Math.round(v * steps) / steps + 0.0;
    }
}
