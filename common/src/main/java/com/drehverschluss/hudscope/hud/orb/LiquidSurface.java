package com.drehverschluss.hudscope.hud.orb;

/**
 * Surface of one layer (liquid, absorption, trail, preview): a flat ellipse as seen from slightly above, as a back and a
 * front edge per column, in whole rows from the bottom. The ellipse ends at the glass, also while the surface leans.
 */
final class LiquidSurface {
    static final int ROWS = 55;
    static final float RADIUS = 27.5f;
    /** Half height of the ellipse in rows at the widest place of the glass, and the smallest one. */
    static final float DEPTH = 2.9f;
    private static final float MIN_DEPTH = 0.8f;

    final int[] back = new int[ROWS];
    final int[] front = new int[ROWS];
    private float level;

    /**
     * @param level  rows from the bottom, 0 = empty, 55 = full: no surface then
     * @param waves  small waves per column, at the back edge
     * @param wavesFront the same at the front edge
     * @param tilt   {@link Slosh#tilt}
     * @param bounce {@link Slosh#bounce}
     */
    void update(float level, float[] waves, float[] wavesFront, float tilt, float bounce) {
        this.level = level;
        if (level <= 0f || level >= ROWS) {
            int row = level <= 0f ? 0 : ROWS;
            java.util.Arrays.fill(back, row);
            java.util.Arrays.fill(front, row);
            return;
        }
        // little room near the bottom and the top: the liquid moves less there
        float room = Math.min(level, ROWS - level);
        float calm = Math.min(1f, room / 3f);
        float swing = Math.min(1f, 0.55f * room / Slosh.MAX_TILT);
        float lean = tilt * swing / RADIUS;
        float heave = bounce * swing;
        float half = halfWidth(level);
        float right = halfWidth(level + lean * half - heave);
        float left = halfWidth(level - lean * half - heave);
        float centre = (right - left) / 2f;
        float width = Math.max(1f, (right + left) / 2f);
        float depth = Math.max(MIN_DEPTH, DEPTH * width / RADIUS);
        for (int i = 0; i < ROWS; i++) {
            float x = i - 27;
            float u = (x - centre) / width;
            float inside = 1f - u * u;
            float s = Math.min(1f, u * u);
            float y = level + lean * x + heave * (1f - 3f * s + s * s);
            float h = inside > 0f ? depth * (float) Math.sqrt(inside) : 0f;
            int b = Math.round(y + h + calm * waves[i]);
            int f = Math.round(y - h + calm * wavesFront[i]);
            b = Math.max(1, Math.min(ROWS, b));
            f = Math.max(0, Math.min(ROWS, f));
            back[i] = b;
            front[i] = Math.abs(u) <= 1.02f ? Math.min(f, b - 1) : Math.min(f, b);
        }
    }

    /** Keeps the surface below a row (the ice lid). */
    void below(int row) {
        for (int i = 0; i < ROWS; i++) {
            back[i] = Math.min(back[i], row);
            front[i] = Math.min(front[i], Math.max(0, back[i] - 1));
        }
    }

    /** Takes over another surface: this layer adds nothing on top of it. */
    void same(LiquidSurface other) {
        level = other.level;
        System.arraycopy(other.back, 0, back, 0, ROWS);
        System.arraycopy(other.front, 0, front, 0, ROWS);
    }

    float level() {
        return level;
    }

    /** Row in the middle of the surface in this column (-27 to 27). */
    float middle(int column) {
        int i = Math.max(0, Math.min(ROWS - 1, column + 27));
        return (back[i] + front[i]) / 2f;
    }

    /** Half width of the glass at a height in rows from the bottom. */
    static float halfWidth(float row) {
        float y = row - RADIUS;
        return (float) Math.sqrt(Math.max(0f, RADIUS * RADIUS - y * y));
    }
}
