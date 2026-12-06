package com.drehverschluss.hudscope.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Placeholder shapes from {@link GuiGraphics#fill} in the GUI pixel grid (phase 2, until the graphics and the orb
 * shader arrive). Circles are centred on a pixel corner ({@code cx, cy}); a pixel belongs to a shape if its centre does.
 * Callers wrap many shapes in {@link GuiGraphics#drawManaged} so they go out in one draw call.
 */
public final class Shapes {
    private Shapes() {}

    /** Half width of a circle of radius {@code r} in the pixel row {@code row} (0 = first row below the centre). */
    private static int halfWidth(double r, int rowFromCenter) {
        double dy = rowFromCenter + 0.5;
        double sq = r * r - dy * dy;
        return sq <= 0 ? 0 : (int) Math.round(Math.sqrt(sq));
    }

    /** Filled circle. */
    public static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int y = cy - r; y < cy + r; y++) {
            int half = halfWidth(r, y - cy < 0 ? cy - y - 1 : y - cy);
            if (half > 0) {
                g.fill(cx - half, y, cx + half, y + 1, color);
            }
        }
    }

    /**
     * Circle filled from the bottom: rows below the level in {@code fill}, above it in {@code empty} (0 = leave free).
     *
     * @param level 0-1
     */
    public static void liquid(GuiGraphics g, int cx, int cy, int r, float level, int fill, int empty) {
        int line = cy + r - Math.round(clamp(level) * 2 * r);
        for (int y = cy - r; y < cy + r; y++) {
            int half = halfWidth(r, y - cy < 0 ? cy - y - 1 : y - cy);
            int color = y >= line ? fill : empty;
            if (half > 0 && color != 0) {
                g.fill(cx - half, y, cx + half, y + 1, color);
            }
        }
    }

    /** Band of a circle between two levels (0-1 from the bottom), e.g. the absorption layer on top of the health. */
    public static void band(GuiGraphics g, int cx, int cy, int r, float from, float to, int color) {
        int bottom = cy + r - Math.round(clamp(from) * 2 * r);
        int top = cy + r - Math.round(clamp(to) * 2 * r);
        for (int y = Math.max(top, cy - r); y < Math.min(bottom, cy + r); y++) {
            int half = halfWidth(r, y - cy < 0 ? cy - y - 1 : y - cy);
            if (half > 0) {
                g.fill(cx - half, y, cx + half, y + 1, color);
            }
        }
    }

    /** Full ring between {@code inner} and {@code outer}. */
    public static void ring(GuiGraphics g, int cx, int cy, int inner, int outer, int color) {
        for (int y = cy - outer; y < cy + outer; y++) {
            int row = y - cy < 0 ? cy - y - 1 : y - cy;
            int o = halfWidth(outer, row);
            int i = halfWidth(inner, row);
            if (o <= 0) {
                continue;
            }
            if (i <= 0) {
                g.fill(cx - o, y, cx + o, y + 1, color);
            } else {
                g.fill(cx - o, y, cx - i, y + 1, color);
                g.fill(cx + i, y, cx + o, y + 1, color);
            }
        }
    }

    /**
     * Outer half of a ring (the groove of an orb frame): the left half for the left orb, the right half for the right
     * one, filled from the bottom (0 deg) over the outside up to the top (180 deg) like the measurement list says.
     *
     * @param left  true: left half (left orb)
     * @param level 0-1; rows below the level in {@code fill}, the rest in {@code empty}
     */
    public static void halfRing(GuiGraphics g, int cx, int cy, int inner, int outer, boolean left, float level, int fill, int empty) {
        int line = cy + outer - Math.round(clamp(level) * 2 * outer);
        for (int y = cy - outer; y < cy + outer; y++) {
            int row = y - cy < 0 ? cy - y - 1 : y - cy;
            int o = halfWidth(outer, row);
            int i = halfWidth(inner, row);
            int color = y >= line ? fill : empty;
            if (o <= 0 || o <= i || color == 0) {
                continue;
            }
            if (left) {
                g.fill(cx - o, y, cx - i, y + 1, color);
            } else {
                g.fill(cx + i, y, cx + o, y + 1, color);
            }
        }
    }

    /** One pixel frame inside the rectangle. */
    public static void outline(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y + 1, x + 1, y + h - 1, color);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Dashed one pixel frame (every second pixel), for empty skill slots. */
    public static void dashed(GuiGraphics g, int x, int y, int w, int h, int color) {
        for (int i = 0; i < w; i += 2) {
            g.fill(x + i, y, x + i + 1, y + 1, color);
            g.fill(x + i, y + h - 1, x + i + 1, y + h, color);
        }
        for (int i = 2; i < h - 1; i += 2) {
            g.fill(x, y + i, x + 1, y + i + 1, color);
            g.fill(x + w - 1, y + i, x + w, y + i + 1, color);
        }
    }

    /** Text centred on {@code x} with shadow. */
    public static void centered(GuiGraphics g, Font font, String text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color, true);
    }

    private static float clamp(float v) {
        return Float.isNaN(v) ? 0f : Math.max(0f, Math.min(1f, v));
    }
}
