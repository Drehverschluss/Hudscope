package com.drehverschluss.hudscope.theme;

import net.minecraft.resources.ResourceLocation;

/**
 * One graphic of a theme as it is drawn: a texture of its own (outside every atlas), its size in GUI pixels, and where the box of its
 * part (its place in the HUD) sits in it.
 * <p>
 * A picture may have a higher resolution: with {@link #scale} s one GUI pixel is s x s pixels of the PNG. Everything here is in GUI
 * pixels all the same, so the code draws a picture of any scale the same way; only the texture differs: scale 1 is the PNG itself,
 * filtered NEAREST like the GUI atlas, a higher scale a {@link ScaledTexture} (linear with mipmaps) under a location of its own.
 *
 * @param texture   what {@code GuiGraphics.blit} binds: the PNG for scale 1, else the location of its {@link ScaledTexture} (also at scale 1 if
 *                  the PNG is not the one of the highest resource pack)
 * @param width     size in GUI pixels (the PNG divided by its scale)
 * @param height    size in GUI pixels (overlays: all stages)
 * @param x         where the picture starts, from the left edge of the box (0 or less)
 * @param y         from the top edge of the box (0 or less)
 * @param boxWidth  size of the box
 * @param boxHeight size of the box (overlays: of one stage)
 * @param theme     the theme the file belongs to (for the log, and so overlays follow their canvas)
 * @param edges     how far the opaque pixels reach beyond the box
 * @param pixels    ARGB pixels, only kept for the medallion graphics the code draws as rectangles (always scale 1); else null
 * @param source    the PNG
 * @param scale     PNG pixels per GUI pixel (1 to {@link ThemeManager#MAX_SCALE})
 * @param pack      the resource pack the PNG comes from
 * @param soft      orb frames: {@link #SOFT_GLASS}, {@link #SOFT_GROOVE} where the frame hides a fill that reaches a little under it
 *                  (checked when loading); 0 for every other graphic
 */
public record Graphic(ResourceLocation texture, int width, int height, int x, int y, int boxWidth, int boxHeight, ResourceLocation theme,
        Edges edges, int[] pixels, ResourceLocation source, int scale, String pack, int soft) {
    /**
     * The orb frame is opaque all around the glass from the edge of the liquid's GUI pixels on: the liquid may reach under it, so the
     * frame draws the visible edge of the glass at its own resolution.
     */
    public static final int SOFT_GLASS = 1;
    /** The same for the groove (inner and outer side, and at both ends). */
    public static final int SOFT_GROOVE = 2;

    public boolean softGlass() {
        return (soft & SOFT_GLASS) != 0;
    }

    public boolean softGroove() {
        return (soft & SOFT_GROOVE) != 0;
    }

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

    /** Same size and same place of the box (in GUI pixels): graphics drawn on top of each other. */
    public boolean sameShape(Graphic other) {
        return width == other.width && height == other.height && x == other.x && y == other.y;
    }

    /** For the log: "30 x 33 with its place at 2,2" (in GUI pixels). */
    public String describe() {
        return width + " x " + height + (scale > 1 ? " GUI pixels (scale " + scale + ")" : "") + " with its place at " + -x + "," + -y;
    }
}
