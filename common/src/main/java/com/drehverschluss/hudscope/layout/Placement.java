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
 * @param x      deviation or offset in GUI pixels, positive to the right
 * @param y      deviation or offset in GUI pixels, positive downwards
 * @param hidden the part is not drawn (only parts that {@link HudPart#hideable()})
 */
public record Placement(HudAnchor anchor, int x, int y, boolean hidden) {
    /** The default layout: attached, at the default place, shown. */
    public static final Placement DEFAULT = new Placement(null, 0, 0, false);

    public boolean attached() {
        return anchor == null;
    }

    public boolean isDefault() {
        return equals(DEFAULT);
    }

    /** Attached again, at its default place; hidden stays. */
    public Placement attach() {
        return new Placement(null, 0, 0, hidden);
    }

    /** Attached, this far from its default place. */
    public Placement attached(int dx, int dy) {
        return new Placement(null, dx, dy, hidden);
    }

    /** Detached, on this screen anchor with this offset. */
    public Placement detached(HudAnchor screenAnchor, int offsetX, int offsetY) {
        return new Placement(screenAnchor, offsetX, offsetY, hidden);
    }

    public Placement hidden(boolean hide) {
        return new Placement(anchor, x, y, hide);
    }
}
