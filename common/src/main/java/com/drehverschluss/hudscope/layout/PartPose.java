package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.layout.HudLayout.Rect;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;

/**
 * Where a part with a size really is. The HUD is laid out and drawn as if nothing had a size; this moves and scales what is drawn at
 * {@code from} to the real place. Only there while a part of the HUD has a size other than 1 ({@link HudLayout#sized()}).
 *
 * @param x     real left edge, HUD pixels, on a whole screen pixel
 * @param y     real top, HUD pixels, on a whole screen pixel
 * @param scale size of the part together with the ones of its parents
 * @param from  the place without sizes, where it is drawn
 */
public record PartPose(double x, double y, double scale, Rect from) {
    private static final double SAME = 1e-6;

    /** A column of the drawing as a real one. */
    public double realX(double drawnX) {
        return x + (drawnX - from.x()) * scale;
    }

    /** The column of the drawing at a real one. */
    public double drawnX(double realX) {
        return from.x() + (realX - x) / scale;
    }

    public double realY(double drawnY) {
        return y + (drawnY - from.y()) * scale;
    }

    /** What is drawn in this rectangle takes these real pixels. */
    public Rect real(Rect drawn) {
        int left = Mth.floor(realX(drawn.x()) + SAME);
        int top = Mth.floor(realY(drawn.y()) + SAME);
        return new Rect(left, top, Mth.ceil(realX(drawn.right()) - SAME) - left, Mth.ceil(realY(drawn.bottom()) - SAME) - top);
    }

    /** Both can be drawn in one go. */
    public boolean same(PartPose other) {
        return Math.abs(scale - other.scale) < SAME && Math.abs(realX(0) - other.realX(0)) < SAME && Math.abs(realY(0) - other.realY(0)) < SAME;
    }

    /** From HUD pixels to the drawing of the part. Uniform in all axes, so item lighting stays the same. */
    public void apply(PoseStack pose) {
        pose.translate(x, y, 0);
        pose.scale((float) scale, (float) scale, (float) scale);
        pose.translate(-from.x(), -from.y(), 0);
    }

    /** The same while the pose of another part is on: undoes that one first. */
    public void applyWithin(PoseStack pose, PartPose outer) {
        double factor = scale / outer.scale;
        pose.translate(outer.from.x() + (x - outer.x) / outer.scale, outer.from.y() + (y - outer.y) / outer.scale, 0);
        pose.scale((float) factor, (float) factor, (float) factor);
        pose.translate(-from.x(), -from.y(), 0);
    }
}
