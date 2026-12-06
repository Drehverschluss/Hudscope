package com.drehverschluss.hudscope.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Placeholder shapes from {@link GuiGraphics#fill} in the GUI pixel grid (belt, slots and badges until the graphics
 * arrive in phase 4). Circles are centred on a pixel corner ({@code cx, cy}); a pixel belongs to a shape if its centre does.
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
}
