package com.drehverschluss.hudscope.theme;

import net.minecraft.resources.ResourceLocation;

/**
 * One graphic of a theme as it is drawn: a texture of its own (outside every atlas, filtered NEAREST like the GUI atlas), its size, and
 * where the box of its part sits in it.
 *
 * @param texture  full path of the PNG, as {@code GuiGraphics.blit} takes it
 * @param width    size of the PNG
 * @param height   size of the PNG (overlays: all stages)
 * @param x        where the canvas starts, from the left edge of the box (0 or less)
 * @param y        from the top edge of the box (0 or less)
 * @param theme    the theme the file belongs to (for the log, and so overlays follow their canvas)
 * @param edges    how far the opaque pixels reach beyond the box (canvas graphics), else {@link Edges#NONE}
 * @param pixels   ARGB pixels, only kept for the medallion graphics the code draws as rectangles; else null
 */
public record Graphic(ResourceLocation texture, int width, int height, int x, int y, ResourceLocation theme, Edges edges, int[] pixels) {
    /**
     * How far the opaque pixels of a canvas reach beyond its box, in GUI pixels (0 or more).
     *
     * @param up    above the box (crown)
     * @param down  below it
     * @param left  left of it (outer side of the left orb frame)
     * @param right right of it
     */
    public record Edges(int up, int down, int left, int right) {
        public static final Edges NONE = new Edges(0, 0, 0, 0);
    }
}
