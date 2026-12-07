package com.drehverschluss.hudscope.hud;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Text helpers of the HUD. */
public final class Texts {
    /** Dark outline around numbers on the belt. */
    public static final int OUTLINE = 0xFF0E080E;

    private Texts() {}

    /**
     * Text centred on the pixel edge {@code x}, with a one pixel outline on all eight sides and no shadow. All copies go
     * out in one draw call. The alpha of the colour also applies to the outline.
     */
    public static void outlined(GuiGraphics g, Font font, String text, int x, int y, int color) {
        outlined(g, font, text, x, y, color, OUTLINE);
    }

    /** @param outlineColor its alpha is ignored */
    public static void outlined(GuiGraphics g, Font font, String text, int x, int y, int color, int outlineColor) {
        int left = x - font.width(text) / 2;
        int outline = color & 0xFF000000 | outlineColor & 0xFFFFFF;
        g.drawManaged(() -> {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx != 0 || dy != 0) {
                        g.drawString(font, text, left + dx, y + dy, outline, false);
                    }
                }
            }
            g.drawString(font, text, left, y, color, false);
        });
    }
}
