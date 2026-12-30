package com.drehverschluss.hudscope.layer;

/** Where something is drawn, in GUI pixels; not always whole ones. */
public record LayerBox(double left, double top, double right, double bottom) {
    public double width() {
        return right - left;
    }

    public double height() {
        return bottom - top;
    }

    public LayerBox moved(double dx, double dy) {
        return new LayerBox(left + dx, top + dy, right + dx, bottom + dy);
    }

    /** The smallest box around both. */
    public LayerBox around(LayerBox other) {
        return new LayerBox(Math.min(left, other.left), Math.min(top, other.top), Math.max(right, other.right), Math.max(bottom, other.bottom));
    }

    /** Both have something in common, or there is less than {@code gap} between them. */
    public boolean near(LayerBox other, double gap) {
        return left < other.right + gap && other.left < right + gap && top < other.bottom + gap && other.top < bottom + gap;
    }
}
