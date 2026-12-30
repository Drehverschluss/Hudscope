package com.drehverschluss.hudscope.layer;

/** While a moved layer is drawn: its clips ({@code GuiGraphics.enableScissor}) move and grow with it, the game does that only for the pose. */
public final class LayerClip {
    private static LayerPlacement.Shift shift;

    private LayerClip() {}

    /** @param moved null: draw as usual */
    public static void set(LayerPlacement.Shift moved) {
        shift = moved;
    }

    /** @param end the right edge, else the left one */
    public static int x(int x, boolean end) {
        return shift == null ? x : round(x * shift.scale() + shift.x(), end);
    }

    /** @param end the lower edge, else the upper one */
    public static int y(int y, boolean end) {
        return shift == null ? y : round(y * shift.scale() + shift.y(), end);
    }

    private static int round(double v, boolean up) {
        return (int) (up ? Math.ceil(v - 1e-4) : Math.floor(v + 1e-4));
    }
}
