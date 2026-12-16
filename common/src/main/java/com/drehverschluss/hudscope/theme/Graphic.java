package com.drehverschluss.hudscope.theme;

import net.minecraft.resources.ResourceLocation;

/**
 * One graphic of a theme as it is drawn: a texture of its own (outside every atlas, filtered NEAREST like the GUI atlas), its size, and
 * where the box of its part (its place in the HUD) sits in it.
 *
 * @param texture   full path of the PNG, as {@code GuiGraphics.blit} takes it
 * @param width     size of the PNG
 * @param height    size of the PNG (overlays: all stages)
 * @param x         where the picture starts, from the left edge of the box (0 or less)
 * @param y         from the top edge of the box (0 or less)
 * @param boxWidth  size of the box
 * @param boxHeight size of the box (overlays: of one stage)
 * @param theme     the theme the file belongs to (for the log, and so overlays follow their canvas)
 * @param edges     how far the opaque pixels reach beyond the box
 * @param pixels    ARGB pixels, only kept for the medallion graphics the code draws as rectangles; else null
 */
public record Graphic(ResourceLocation texture, int width, int height, int x, int y, int boxWidth, int boxHeight, ResourceLocation theme,
        Edges edges, int[] pixels) {
    /**
     * How far the opaque pixels of a graphic reach beyond its box, in GUI pixels (0 or more).
     *
     * @param up    above the box (crown)
     * @param down  below it
     * @param left  left of it (outer side of the left orb frame)
     * @param right right of it
     */
    public record Edges(int up, int down, int left, int right) {
        public static final Edges NONE = new Edges(0, 0, 0, 0);

        /** The larger reach on each side. */
        public Edges max(Edges other) {
            return new Edges(Math.max(up, other.up), Math.max(down, other.down), Math.max(left, other.left), Math.max(right, other.right));
        }
    }

    /** The picture is larger than its box. */
    public boolean oversized() {
        return x < 0 || y < 0 || x + width > boxWidth || y + height > boxHeight;
    }

    /** Same size and same place of the box: graphics drawn on top of each other. */
    public boolean sameShape(Graphic other) {
        return width == other.width && height == other.height && x == other.x && y == other.y;
    }

    /** For the log: "30 x 33 with its place at 2,2". */
    public String describe() {
        return width + " x " + height + " with its place at " + -x + "," + -y;
    }
}
