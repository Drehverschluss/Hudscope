package com.drehverschluss.hudscope.theme;

import java.util.BitSet;

/**
 * GUI pixels of a picture, by the coordinates of its place: the opaque ones of an orb frame, the ones an animation ever draws on
 * ({@code hud.belt.HiddenAnimations}).
 *
 * @param x    where the picture starts in its place
 * @param bits row by row
 */
public record Cells(int x, int y, int width, int height, BitSet bits) {
    /** The GUI pixels in which every pixel of the picture is fully opaque. */
    static Cells opaque(int[] pixels, int w, int h, int scale, int x, int y) {
        Cells cells = new Cells(x, y, w / scale, h / scale, new BitSet());
        cells.bits.set(0, cells.width * cells.height);
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 != 255) {
                    cells.bits.clear(py / scale * cells.width + px / scale);
                }
            }
        }
        return cells;
    }

    /** Adds the GUI pixels in which a picture of the same size has anything at all. */
    void addVisible(int[] pixels, int w, int h, int scale) {
        for (int py = 0; py < h; py++) {
            for (int px = 0; px < w; px++) {
                if (pixels[py * w + px] >>> 24 != 0) {
                    bits.set(py / scale * width + px / scale);
                }
            }
        }
    }

    /** By coordinates of the place; false outside the picture. */
    public boolean at(int px, int py) {
        int cx = px - x;
        int cy = py - y;
        return cx >= 0 && cy >= 0 && cx < width && cy < height && bits.get(cy * width + cx);
    }
}
