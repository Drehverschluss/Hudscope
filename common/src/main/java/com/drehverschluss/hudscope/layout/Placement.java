package com.drehverschluss.hudscope.layout;

/**
 * Where the player put a HUD part (config {@code layout.<part>}). Only what differs from the default layout is stored:
 * <ul>
 *     <li>{@code anchor == null}: attached to its parent at its dock point; {@code x}, {@code y} are the deviation from its default place
 *     (0, 0 = the default layout). For the belt, which has no parent, the screen anchor {@link HudAnchor#BOTTOM_CENTER}.</li>
 *     <li>{@code anchor != null}: detached, on that screen anchor; {@code x}, {@code y} count from the matching edge of the screen to the
 *     matching edge of the place ({@link HudAnchor#resolveX}), in GUI pixels of the HUD.</li>
 * </ul>
 *
 * @param anchor screen anchor of a detached part, null: attached
 * @param x      deviation (in pixels of the parent, so it grows with it) or offset in GUI pixels, positive to the right
 * @param y      deviation or offset in GUI pixels, positive downwards
 * @param hidden the part is not drawn (only parts that {@link HudPart#hideable()})
 * @param layer  what lies in front of what ({@link HudLayers}), null: the layer of the theme, else the default one
 * @param scale  the size the player wants, 1: the usual one; on top of the size of the parent while attached. {@link HudLayout} may show it
 *               smaller where it does not fit on the screen
 * @param overflow the player made the part larger than what fits on the screen, so it is shown in that size and may stick out
 * @param vertical a skill bar stands upright (only {@link HudPart#skillBar()})
 * @param auto     a skill bar is shown while something is in it ({@link SkillBars#shown}); never together with {@code hidden}
 */
public record Placement(HudAnchor anchor, int x, int y, boolean hidden, Integer layer, double scale, boolean overflow, boolean vertical, boolean auto) {
    public static final double MIN_SCALE = 0.5;
    public static final double MAX_SCALE = 2;

    /** The default layout: attached, at the default place, shown, on the usual layer, in the usual size. */
    public static final Placement DEFAULT = new Placement(null, 0, 0, false, null, 1, false, false, false);

    public boolean attached() {
        return anchor == null;
    }

    public boolean isDefault() {
        return equals(DEFAULT);
    }

    /** Attached again, at its default place; hidden, the layer, the size and upright stay. */
    public Placement attach() {
        return new Placement(null, 0, 0, hidden, layer, scale, overflow, vertical, auto);
    }

    /** Attached, this far from its default place. */
    public Placement attached(int dx, int dy) {
        return new Placement(null, dx, dy, hidden, layer, scale, overflow, vertical, auto);
    }

    /** Detached, on this screen anchor with this offset. */
    public Placement detached(HudAnchor screenAnchor, int offsetX, int offsetY) {
        return new Placement(screenAnchor, offsetX, offsetY, hidden, layer, scale, overflow, vertical, auto);
    }

    /** Always hidden, or always shown. */
    public Placement hidden(boolean hide) {
        return new Placement(anchor, x, y, hide, layer, scale, overflow, vertical, false);
    }

    /** Shown only while something is in it (skill bars). */
    public Placement automatic() {
        return new Placement(anchor, x, y, false, layer, scale, overflow, vertical, true);
    }

    /** Hidden, automatic or shown like the other one. */
    public Placement visibleLike(Placement other) {
        return other.auto ? automatic() : hidden(other.hidden);
    }

    /** The next of the three states of a skill bar: automatic, shown, hidden, and again. */
    public Placement nextVisibility() {
        return auto ? hidden(false) : hidden ? automatic() : hidden(true);
    }

    /** On this layer; null: the one of the theme, else the default one. */
    public Placement onLayer(Integer newLayer) {
        return new Placement(anchor, x, y, hidden, newLayer, scale, overflow, vertical, auto);
    }

    /** Upright or across. */
    public Placement upright(boolean stand) {
        return new Placement(anchor, x, y, hidden, layer, scale, overflow, stand, auto);
    }

    /** In this size (kept between {@link #MIN_SCALE} and {@link #MAX_SCALE}); @param beyond it may stick out of the screen */
    public Placement sized(double newScale, boolean beyond) {
        return new Placement(anchor, x, y, hidden, layer, Math.max(MIN_SCALE, Math.min(MAX_SCALE, newScale)), beyond, vertical, auto);
    }
}
