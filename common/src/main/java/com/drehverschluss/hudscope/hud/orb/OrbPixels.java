package com.drehverschluss.hudscope.hud.orb;

import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.Theme;
import com.drehverschluss.hudscope.theme.ThemeManager;
import net.minecraft.client.gui.GuiGraphics;

/**
 * The orb picture computed per GUI pixel on the CPU: the same rules as the core shader {@code orb.fsh} (keep both in
 * sync). Used as the fallback when the shader is not available: the pixels of a row are merged into runs of one colour
 * and drawn with {@link GuiGraphics#fill} inside one {@code drawManaged} block (phase 1, variant M).
 */
final class OrbPixels {
    private OrbPixels() {}

    /**
     * Draws one orb with its groove.
     *
     * @param x      quad origin (left edge of pixel 0 of the 73 x 73 quad)
     * @param y      quad origin (top edge)
     * @param soft   {@link Graphic#SOFT_GLASS}, {@code SOFT_GROOVE}: liquid and groove reach under the frame
     */
    static void draw(GuiGraphics g, int x, int y, OrbView v, int soft) {
        Colors c = new Colors(v, soft);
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
        if (d2 < c.liquidTo) {
            liquid(cx, cy, d2, v, c, col);
            return argb(col);
        }
        if (d2 > c.grooveIn && d2 < c.grooveOut) {
            float outward = cx * v.side();
            float angle = (float) Math.toDegrees(Math.atan2(outward, cy));
            if (angle < c.grooveMin || angle > c.grooveMax) {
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
        // the pixels under a soft frame take the row and column next to them
        int row = Math.max(0, Math.min(54, 27 - cy));
        int column = Math.max(0, Math.min(54, cx + 27));
        int a = (int) v.columns()[column];
        int b = (int) v.columns()[column + 55];
        int e = (int) v.columns()[column + 110];
        int lifeFront = a >> 6 & 63;
        int goldBack = a >> 12 & 63;
        int goldFront = a >> 18 & 63;
        int trailBack = b & 63;
        int trailFront = b >> 6 & 63;
        int previewBack = b >> 12 & 63;
        int previewFront = b >> 18 & 63;
        boolean hasGold = goldFront > lifeFront;
        int step = d2 > 620f ? 2 : d2 > 440f ? 1 : 0; // towards the glass

        if (row < goldBack) {
            if (row >= goldFront) {
                surface(col, row, goldBack, goldFront, hasGold ? c.goldSurface : c.surface, hasGold ? c.goldEdge : c.surfaceEdge,
                        hasGold ? c.goldFront : c.surfaceFront);
            } else if (row >= lifeFront) {
                set(col, row == lifeFront ? c.goldFront : c.gold);
                scale(col, step == 2 ? 0.68f : step == 1 ? 0.84f : 1f);
            } else {
                set(col, c.tones[tone(cx, row, lifeFront, step, v.spot())]);
            }
            if (row < lifeFront || !hasGold) {
                mix(col, c.surface, 0.45f * v.pulse());
                mixWhite(col, 0.45f * v.flash());
            }
        } else {
            set(col, c.glass);
            scale(col, step == 2 ? 0.66f : step == 1 ? 0.82f : 1f);
            mix(col, c.bottom, 0.3f * v.pulse());
            mix(col, c.top, 0.35f * v.flash());
            if (row < trailBack) {
                mix(col, c.trail, row == trailBack - 1 ? 0.9f : row >= trailFront ? 0.78f : 0.6f);
            }
            if (row < previewBack) {
                mix(col, row >= previewFront ? c.surface : c.tones[2], v.preview().strength());
            }
        }
        if (row + 1 == (e & 63)) {
            set(col, c.line);
        } else if (row + 1 == (e >> 6 & 63)) {
            mix(col, c.line, v.preview().strength());
        }
        for (float packed : v.bubbles()) {
            int bubble = (int) packed;
            if (bubble != 0) {
                bubble(col, column - (bubble & 63), row - (bubble >> 6 & 63), bubble >> 12, row < goldBack, hasGold && row >= lifeFront, c);
            }
        }
        int sx = v.side() > 0 ? SEED_X : 0;
        int sy = v.side() > 0 ? SEED_Y : 0;
        int band = band(d2);
        cold(col, cx, cy, row, band, row < goldBack, sx, sy, v.cold(), c);
        heat(col, cx, cy, row, band, row < goldBack, goldBack, sx, sy, v.heat(), c);
        mix(col, c.flash, 0.55f * v.cold().flash());
        float gloss = gloss(cx, -cy);
        if (gloss > 0f) {
            mix(col, c.gloss, gloss);
        }
    }

    /** Integer hash of a pixel, 0-255; the same as {@code hash8} in the shader (uint arithmetic there, int with >>> here). */
    static int hash(int x, int y) {
        int h = (x + 128) * 374761393 + (y + 128) * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        h = h ^ h >>> 16;
        return h >>> 24;
    }

    private static final float[] BANDS = {702.25f, 650.25f, 600.25f, 552.25f, 506.25f, 462.25f, 420.25f, 380.25f};

    /** Distance band from the glass: 0 = outermost ring of the liquid, 8 = 8 or more pixels inside. */
    static int band(float d2) {
        for (int i = 0; i < BANDS.length; i++) {
            if (d2 > BANDS[i]) {
                return i;
            }
        }
        return BANDS.length;
    }

    /** Seed of the patterns in the right orb (other ones, not mirrored); the left orb keeps the patterns of phase 13. Like {@code seedOf}. */
    private static final int SEED_X = 41;
    private static final int SEED_Y = 23;

    /** Ice lid, crystals, rime, frost over the glass: like {@code cold} in the shader. */
    private static void cold(float[] col, int cx, int cy, int row, int e, boolean filled, int sx, int sy, OrbView.Cold k, Colors c) {
        if (k.deck() >= 0 && row >= k.deck()) {
            mix(col, c.ice, filled ? 0.55f : 0.38f);
            if (row == k.deck()) {
                mix(col, c.frost, 0.7f);
            } else if (((3 * cx + 2 * row + 210) % 13 == 0 || (2 * cx - 3 * row + 300) % 17 == 0) && hash((cx + 64) >> 2, row >> 2) < 150) {
                mix(col, c.crack, 0.6f);
            }
        }
        if (k.crystals() > 0f) {
            float reach = k.crystals() * (1 + hash((cx + sx + 64) >> 1, (cy + sy + 64) >> 1) % 7);
            if (e < reach) {
                mix(col, e >= reach - 1f ? c.ice : c.frost, e >= reach - 1f ? 0.6f : 0.75f);
            }
        }
        if (e == 0 && k.rime() > 0f && hash(cx + sx, cy + sy) < 255f * k.rime()) {
            mix(col, c.frost, 0.8f);
        }
        if (k.frost() > 0f) {
            mix(col, c.frost, 0.15f * k.frost());
            if (hash(cx + 17 + sx, cy + 5 + sy) < 16f * k.frost()) {
                mix(col, c.frost, 0.7f);
            }
        }
    }

    /** Soot with embers, glowing rim, sooted glass with glowing cracks, steam in the empty glass: like {@code heat} in the shader. */
    private static void heat(float[] col, int cx, int cy, int row, int e, boolean filled, int surface, int sx, int sy, OrbView.Heat k, Colors c) {
        int hx = cx + sx;
        int hy = cy + sy;
        if (k.soot() > 0f) {
            float reach = k.soot() * (1 + hash((hx + 64) >> 1, (hy + 96) >> 1) % 7);
            if (e < reach) {
                if (e >= reach - 1f) {
                    mix(col, c.charred, 0.7f);
                } else {
                    mix(col, c.soot, 0.85f);
                }
                int h = hash(hx + 3, hy + 11);
                if (h < 36) {
                    int f = hash(hx + 2 * hy + 64, k.step() + h) & 3;
                    if (f == 0) {
                        mix(col, c.ember, 0.35f);
                    } else if (f == 3) {
                        mix(col, c.emberHot, 0.9f);
                    } else {
                        mix(col, c.ember, 0.85f);
                    }
                }
            }
        }
        if (e == 0 && k.rim() > 0f && hash(hx + 5, hy + 9) < 255f * k.rim()) {
            mix(col, c.ember, 0.45f + 0.4f * k.pulse());
        }
        if (k.scorched() > 0f) {
            mix(col, c.sootVeil, 0.38f * k.scorched());
            if (hash(hx + 29, hy + 13) < 7f * k.scorched()) {
                mix(col, c.ember, 0.75f);
            } else if (e < 8 && ((hx + hy + 300) % 11 == 0 || (hx - hy + 300) % 13 == 0) && hash((hx + 64) >> 2, (hy + 64) >> 2) < 90) {
                c.crackGlow[0] = c.ember[0] + (c.emberHot[0] - c.ember[0]) * k.pulse();
                c.crackGlow[1] = c.ember[1] + (c.emberHot[1] - c.ember[1]) * k.pulse();
                c.crackGlow[2] = c.ember[2] + (c.emberHot[2] - c.ember[2]) * k.pulse();
                mix(col, c.crackGlow, 0.85f * k.scorched());
            }
        }
        int steam = Math.round(k.steam() * STEAM_DENSITY);
        int above = row - surface;
        if (steam > 0 && !filled && above < STEAM_ROWS && hash((hx + 64) >> 1, (hy + k.step() + 64) >> 1) < steam * (STEAM_ROWS - above) / STEAM_ROWS) {
            mix(col, c.steam, 0.3f);
        }
    }

    /** Steam in the empty glass: at most this share of 255 of the pixels right above the surface, fading out over this many rows. */
    static final int STEAM_DENSITY = 120;
    private static final int STEAM_ROWS = 14;

    /** The surface seen from slightly above: a line at the back, a line at the front if there is room. */
    private static void surface(float[] col, int row, int back, int front, float[] middle, float[] backLine, float[] frontLine) {
        set(col, row == back - 1 ? backLine : row == front && back - front > 2 ? frontLine : middle);
    }

    /** Tone of the liquid: 0 = middle of the bright spot, 2 = body, 4 = at the glass. */
    private static int tone(int cx, int row, int front, int step, float[] spot) {
        int tone = 2 + step;
        if (row < 8) {
            tone++;
        }
        if (row >= front - 2) {
            tone--;
        }
        float dx = cx - spot[0];
        float dy = row - spot[1];
        float w = spot[2] * spot[2];
        float h = spot[3] * spot[3];
        float at = dx * dx * h + dy * dy * w;
        if (at < w * h) {
            tone -= at * 4f < w * h ? 2 : 1;
        }
        return Math.max(0, Math.min(4, tone));
    }

    /** One bubble: a ring with a highlight, faint in the liquid and clear on the surface; or the drops of a popped one. */
    private static void bubble(float[] col, int dx, int dy, int kind, boolean inLiquid, boolean inGold, Colors c) {
        int ax = Math.abs(dx);
        if (ax > 3 || dy < -3 || dy > 3) {
            return;
        }
        if (kind >= Bubbles.SPLASH) {
            if (dx == 0 && (dy == 0 || kind == Bubbles.SPLASH_FALLING && dy == 1)) {
                mix(col, c.gloss, 0.8f);
            }
            return;
        }
        if (kind >= Bubbles.POP_SMALL) {
            boolean drop = kind == Bubbles.POP_SMALL ? ax == 2 && dy == 0 || ax == 1 && dy == 2 : ax == 3 && dy == 0 || ax == 2 && dy == 2 || ax == 0 && dy == 3;
            if (drop) {
                mix(col, c.gloss, 0.75f);
            }
            return;
        }
        boolean onSurface = kind > Bubbles.ON_SURFACE;
        if (!onSurface && !inLiquid) {
            return;
        }
        int size = onSurface ? kind - Bubbles.ON_SURFACE : kind;
        int d = dx * dx + dy * dy;
        boolean light = size == 1 ? d == 0 : dx == -1 && (dy == 1 || size == 3 && dy == 0);
        boolean ring = size == 1 ? d == 1 : size == 2 ? d == 4 || d == 5 : d >= 8 && d <= 10;
        if (light) {
            mix(col, c.gloss, onSurface ? 1f : 0.6f);
        } else if (ring) {
            mix(col, inGold ? c.goldEdge : onSurface ? c.surfaceEdge : c.surface, onSurface ? 0.9f : 0.5f);
        } else if (size == 3 && d < 8 || size == 2 && d < 4) {
            mix(col, inGold ? c.goldFront : c.bottom, onSurface ? 0.75f : 0.2f);
        }
    }

    /** Reflection on the glass, upper left on both orbs: an oval of 6 x 4 pixels and a small dot next to it. */
    private static float gloss(int x, int y) {
        if (y >= 17 && y <= 20) {
            int from = y == 20 ? -13 : y == 18 ? -15 : -14;
            int to = y == 19 ? -9 : y == 17 ? -11 : -10;
            if (x >= from && x <= to) {
                return x == from || x == to ? 0.6f : 0.88f;
            }
        }
        return (y == 15 || y == 16) && (x == -5 || x == -4) ? 0.62f : 0f;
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
        final float[] goldEdge;
        final float[] goldFront;
        final float[] surfaceEdge;
        final float[] surfaceFront;
        final float[] gloss;
        /** The liquid from the middle of the bright spot (0) to the glass (4). */
        final float[][] tones = new float[5][];
        final float[] line;
        final float[] glass;
        final float[] grooveFill;
        final float[] grooveLine;
        final float[] grooveEmpty;
        /** The groove is drawn between these angles (those of the theme, one degree more at both ends, like the shader). */
        final float grooveMin;
        final float grooveMax;
        /** Squared radii: the liquid up to {@code liquidTo}, the groove between the other two (wider under a soft frame). */
        final float liquidTo;
        final float grooveIn;
        final float grooveOut;
        final float[] frost = rgb(OrbStyle.RIME);
        final float[] ice = rgb(OrbStyle.ICE);
        final float[] crack;
        final float[] flash;
        final float[] soot = rgb(OrbStyle.SOOT);
        final float[] ember = rgb(OrbStyle.EMBER);
        final float[] emberHot = rgb(OrbStyle.EMBER_HOT);
        final float[] steam = rgb(OrbStyle.STEAM);
        /** Tips of the soot: soot with a quarter of ember. The veil over the sooted glass: soot with a little ember. */
        final float[] charred = soot.clone();
        final float[] sootVeil = soot.clone();
        final float[] crackGlow = new float[3];
        final float[] out = new float[3];
        final float[] preview = new float[3];

        Colors(OrbView v, int soft) {
            top = rgb(v.style().top());
            bottom = rgb(v.style().bottom());
            surface = rgb(v.style().surface());
            trail = rgb(v.style().trail());
            gold = rgb(OrbStyle.GOLD);
            goldSurface = white(gold, 0.35f);
            goldEdge = white(gold, 0.7f);
            goldFront = gold.clone();
            scale(goldFront, 0.78f);
            surfaceEdge = white(surface, 0.5f);
            surfaceFront = bottom;
            gloss = white(surface, 0.72f);
            tones[0] = top.clone();
            mix(tones[0], surface, 0.3f);
            tones[1] = top;
            tones[2] = top.clone();
            mix(tones[2], bottom, 0.5f);
            tones[3] = bottom;
            tones[4] = bottom.clone();
            scale(tones[4], 0.72f);
            line = rgb(v.lineColor());
            glass = rgb(v.style().glass());
            grooveFill = rgb(v.grooveFill());
            grooveLine = rgb(v.grooveLine());
            Theme theme = ThemeManager.active();
            grooveEmpty = rgb(theme.colors().grooveEmpty());
            grooveMin = theme.grooveFrom() - OrbRenderer.GROOVE_OVERHANG;
            grooveMax = theme.grooveTo() + OrbRenderer.GROOVE_OVERHANG;
            boolean softGlass = (soft & Graphic.SOFT_GLASS) != 0;
            boolean softGroove = (soft & Graphic.SOFT_GROOVE) != 0;
            liquidTo = softGlass ? OrbRenderer.SOFT_GLASS_PIXELS : OrbRenderer.GLASS_PIXELS;
            grooveIn = softGroove ? 930.25f : 992.25f;
            grooveOut = softGroove ? 1332.25f : 1260.25f;
            crack = ice.clone();
            scale(crack, 0.55f);
            flash = rgb(v.cold().flashColor());
            mix(charred, ember, 0.25f);
            mix(sootVeil, ember, 0.12f);
        }
    }

    private static float[] white(float[] from, float t) {
        float[] col = from.clone();
        mixWhite(col, t);
        return col;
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
