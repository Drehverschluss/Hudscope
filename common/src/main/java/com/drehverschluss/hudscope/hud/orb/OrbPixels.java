package com.drehverschluss.hudscope.hud.orb;

import net.minecraft.client.gui.GuiGraphics;

/**
 * The orb picture computed per GUI pixel on the CPU: the same rules as the core shader {@code orb.fsh} (keep both in
 * sync). Used as the fallback when the shader is not available: the pixels of a row are merged into runs of one colour
 * and drawn with {@link GuiGraphics#fill} inside one {@code drawManaged} block (phase 1, variant M).
 */
final class OrbPixels {
    static final float DIAMETER = 55f;
    private static final float[] BUBBLE_X = {-14f, -6f, 3f, 10f, 17f, -21f};
    private static final float[] BUBBLE_SPEED = {5.0f, 7.5f, 4.2f, 6.3f, 8.1f, 5.6f};
    private static final float[] BUBBLE_OFFSET = {3f, 21f, 40f, 11f, 30f, 47f};

    private OrbPixels() {}

    /**
     * Draws one orb with its groove.
     *
     * @param x quad origin (left edge of pixel 0 of the 71 x 71 quad)
     * @param y quad origin (top edge)
     */
    static void draw(GuiGraphics g, int x, int y, OrbView v) {
        Colors c = new Colors(v);
        int half = OrbRenderer.QUAD_CENTER;
        for (int py = -half; py <= half; py++) {
            int runStart = 0;
            int runColor = 0;
            for (int px = -half; px <= half + 1; px++) {
                int color = px <= half ? color(px, py, v, c) : 0;
                if (color != runColor) {
                    if (runColor != 0) {
                        g.fill(x + half + runStart, y + half + py, x + half + px, y + half + py + 1, runColor);
                    }
                    runStart = px;
                    runColor = color;
                }
            }
        }
    }

    /** Colour of one pixel (offset from the middle pixel), ARGB; 0 = leave free (the frame or the belt shows). */
    static int color(int cx, int cy, OrbView v, Colors c) {
        float d2 = cx * cx + cy * cy;
        float[] col = c.out;
        if (d2 < 756.25f) {
            liquid(cx, cy, d2, v, c, col);
            return argb(col);
        }
        if (d2 > 992.25f && d2 < 1260.25f) {
            float outward = cx * v.side();
            float angle = (float) Math.toDegrees(Math.atan2(outward, cy));
            if (angle < 54f || angle > 176f) {
                return 0;
            }
            boolean inner = d2 < 1056.25f;
            boolean outer = d2 > 1190.25f;
            OrbView.Preview preview = v.preview();
            if (angle <= v.grooveEnd()) {
                grooveFill(col, c, inner, outer);
                mixWhite(col, 0.5f * v.groovePulse());
            } else {
                set(col, c.grooveEmpty);
                if (inner) {
                    scale(col, 0.45f);
                } else if (outer) {
                    scale(col, 1.3f);
                }
                if (angle <= preview.grooveEnd()) {
                    grooveFill(c.preview, c, inner, outer);
                    mix(col, c.preview, preview.strength());
                }
            }
            boolean line = d2 < 1122.25f;
            if (line && angle <= v.grooveLineEnd()) {
                set(col, c.grooveLine);
            } else if (line && angle <= preview.grooveLineEnd()) {
                mix(col, c.grooveLine, preview.strength());
            }
            return argb(col);
        }
        return 0;
    }

    private static void grooveFill(float[] col, Colors c, boolean inner, boolean outer) {
        set(col, c.grooveFill);
        if (inner) {
            scale(col, 0.62f);
        } else if (outer) {
            mixWhite(col, 0.2f);
        }
    }

    private static void liquid(int cx, int cy, float d2, OrbView v, Colors c, float[] col) {
        float row = 27f - cy;
        float time = v.time();
        float lifeTop = waveTop(v.liquidRows(), cx, time);
        float goldTop = waveTop(v.goldRows(), cx, time);
        float trailTop = waveTop(v.trailRows(), cx, time);
        float top = Math.max(lifeTop, goldTop);

        set(col, c.glass);
        mix(col, c.bottom, 0.3f * v.pulse());
        mix(col, c.top, 0.35f * v.flash());
        if (row < lifeTop) {
            boolean deep = row < 17f || (row == 17f && Math.floorMod(cx, 2) == 0);
            set(col, deep ? c.bottom : c.top);
            if (row == top - 1f) {
                set(col, c.surface);
            }
            mix(col, c.surface, 0.45f * v.pulse());
            mixWhite(col, 0.45f * v.flash());
        } else if (row < goldTop) {
            set(col, row == top - 1f ? c.goldSurface : c.gold);
        } else if (row < trailTop) {
            set(col, c.trail);
        }
        OrbView.Preview preview = v.preview();
        float previewTop = waveTop(preview.liquidRows(), cx, time);
        if (row >= top && row < previewTop) {
            mix(col, c.top, preview.strength());
        }
        if (v.lineRow() > 0f && row == v.lineRow() - 1f && row < top - 1f) {
            set(col, c.line);
        } else if (preview.lineRow() > 0f && row == preview.lineRow() - 1f && row < Math.max(top, previewTop) - 1f) {
            mix(col, c.line, preview.strength());
        }
        if (row < top - 2f) {
            for (int i = 0; i < BUBBLE_X.length; i++) {
                if (cx == BUBBLE_X[i] && row == (float) Math.floor(mod(time * BUBBLE_SPEED[i] + BUBBLE_OFFSET[i], DIAMETER))) {
                    mixWhite(col, 0.5f);
                }
            }
        }
        if (d2 > 702.25f) {
            scale(col, 0.82f);
        }
        if (d2 > 462.25f && d2 < 600.25f && cx < 0 && cy < 0) {
            float th = (float) Math.toDegrees(Math.atan2(-cy, -cx));
            if (th >= 28f && th <= 62f) {
                boolean core = d2 > 506.25f && d2 < 552.25f && th >= 36f && th <= 54f;
                mixWhite(col, core ? 0.32f : 0.16f);
            }
        }
    }

    static float waveTop(float top, int column, float time) {
        if (top <= 0f || top >= DIAMETER) {
            return top;
        }
        float w = (float) Math.floor(Math.sin(column * 0.45f + time * 2.6f) * 1.2f + 0.5f);
        return top + Math.max(-1f, Math.min(1f, w));
    }

    private static float mod(float x, float y) {
        return x - y * (float) Math.floor(x / y);
    }

    // ------------------------------------------------------------------------------------------------ colours

    /** The colours of a view as rgb floats 0-1 (like the shader uniforms), and the scratch colours of a pixel. */
    static final class Colors {
        final float[] top;
        final float[] bottom;
        final float[] surface;
        final float[] trail;
        final float[] gold;
        final float[] goldSurface;
        final float[] line;
        final float[] glass;
        final float[] grooveFill;
        final float[] grooveLine;
        final float[] grooveEmpty;
        final float[] out = new float[3];
        final float[] preview = new float[3];

        Colors(OrbView v) {
            top = rgb(v.style().top());
            bottom = rgb(v.style().bottom());
            surface = rgb(v.style().surface());
            trail = rgb(v.style().trail());
            gold = rgb(OrbStyle.GOLD);
            goldSurface = gold.clone();
            mixWhite(goldSurface, 0.45f);
            line = rgb(v.lineColor());
            glass = rgb(OrbStyle.GLASS);
            grooveFill = rgb(v.grooveFill());
            grooveLine = rgb(v.grooveLine());
            grooveEmpty = rgb(OrbStyle.GROOVE_EMPTY);
        }
    }

    static float[] rgb(int argb) {
        return new float[]{(argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f};
    }

    private static void set(float[] col, float[] from) {
        col[0] = from[0];
        col[1] = from[1];
        col[2] = from[2];
    }

    private static void mix(float[] col, float[] other, float t) {
        if (t == 0f) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            col[i] += (other[i] - col[i]) * t;
        }
    }

    private static void mixWhite(float[] col, float t) {
        if (t == 0f) {
            return;
        }
        for (int i = 0; i < 3; i++) {
            col[i] += (1f - col[i]) * t;
        }
    }

    private static void scale(float[] col, float f) {
        for (int i = 0; i < 3; i++) {
            col[i] = Math.min(1f, col[i] * f);
        }
    }

    private static int argb(float[] col) {
        int r = Math.round(Math.max(0f, Math.min(1f, col[0])) * 255f);
        int g = Math.round(Math.max(0f, Math.min(1f, col[1])) * 255f);
        int b = Math.round(Math.max(0f, Math.min(1f, col[2])) * 255f);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
