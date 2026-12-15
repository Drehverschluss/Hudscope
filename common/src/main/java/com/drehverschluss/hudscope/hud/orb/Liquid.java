package com.drehverschluss.hudscope.hud.orb;

/**
 * The liquid of one orb in this frame: the surface of every layer, the bubbles and the bright spot in the lower middle.
 * All of it is computed here once, in whole pixels, for the shader and for the fallback {@link OrbPixels}; both only
 * colour the pixels. The small waves are a sum of three sines with unrelated lengths and speeds, changed by slow noise.
 */
final class Liquid {
    static final int ROWS = LiquidSurface.ROWS;
    /** The numbers in {@link #columns} per column. */
    static final int PARTS = 3;

    private static final double[] WAVE_LENGTH = {37.0, 22.7, 13.9};
    private static final double[] WAVE_SPEED = {1.13, -1.71, 2.57};
    private static final float[] WAVE_HEIGHT = {0.46f, 0.32f, 0.2f};
    /** Phase between the back and the front edge. */
    private static final double[] WAVE_DEPTH = {0.5, 0.9, 1.3};
    /** While boiling (heat 1) the waves are this much higher and run this much faster. */
    private static final float BOIL_HEIGHT = 1.6f;
    private static final double BOIL_SPEED = 1.5;
    /** The liquid line stays this far below the top, where the glass is wide enough to see it. */
    private static final float LINE_MAX = 52f;

    private final int seed;
    private final double pace;
    final Slosh slosh;
    private final Bubbles bubbles;
    private final LiquidSurface life = new LiquidSurface();
    private final LiquidSurface gold = new LiquidSurface();
    private final LiquidSurface trail = new LiquidSurface();
    private final LiquidSurface preview = new LiquidSurface();
    private final float[] waves = new float[ROWS];
    private final float[] wavesFront = new float[ROWS];
    private final double[] phase = new double[WAVE_LENGTH.length];

    /**
     * Four rows (0-55, 6 bits each, exact in a float) per entry: 0-54 back and front edge of the liquid, then of the
     * absorption; 55-109 of the trail, then of the preview; 110-164 the line in the liquid and the line of the preview
     * as row + 1 (0 = none).
     */
    final float[] columns = new float[ROWS * PARTS];
    /** Bright spot: column (-27 to 27), row, half width, half height. */
    final float[] spot = new float[4];

    Liquid(int seed, double pace) {
        this.seed = seed;
        this.pace = pace;
        slosh = new Slosh(seed, (float) pace);
        bubbles = new Bubbles(seed + 77);
        for (int i = 0; i < phase.length; i++) {
            phase[i] = 2 * Math.PI * Noise.random(seed, 500 + i);
        }
    }

    /**
     * Levels of one frame in rows from the bottom (0-55); 0 = not there.
     *
     * @param deck  lowest row of the ice lid (body temperature): above it the liquid is ice, flat and without bubbles; -1 = none
     * @param still 0-1, the cold makes the liquid sluggish: fewer and lower waves, less slosh, fewer and slower bubbles; 1 = it stands
     *              completely still (bubbles that are there stay where they are, like frozen in)
     * @param heat  0-1, simmering and boiling: more, faster and shorter-lived bubbles
     */
    record Levels(float liquid, float gold, float trail, float line, float preview, float previewLine, int deck, float still, float heat) {
        Levels(float liquid, float gold, float trail, float line, float preview, float previewLine) {
            this(liquid, gold, trail, line, preview, previewLine, -1, 0f, 0f);
        }
    }

    private static final float[] CALM = new float[ROWS];

    /**
     * @param seconds time since the start, not wrapped
     * @param dt      since the last frame
     */
    void update(double seconds, float dt, Levels l) {
        float move = 1f - Math.max(0f, Math.min(1f, l.still()));
        waves(seconds * pace, dt * move, l.heat(), move);
        float tilt = slosh.tilt() * move;
        float bounce = slosh.bounce() * move;
        deck = l.deck();
        surface(life, l.liquid(), tilt, bounce);
        layer(gold, l.gold(), life, tilt, bounce);
        layer(trail, l.trail(), gold, tilt, bounce);
        layer(preview, l.preview(), gold, tilt, bounce);
        bubbles.update(dt * move, gold, l.heat(), deck, move);
        pack(l);

        float level = l.gold();
        float height = Math.max(2f, Math.min(10f, level * 0.32f));
        spot[0] = Math.round(4.5f * Noise.smooth(seed + 1, seconds * 0.31));
        spot[1] = Math.round(Math.min(18f, level * 0.48f) + 2.2f * Noise.smooth(seed + 2, seconds * 0.27));
        spot[2] = Math.round(13f + 1.8f * Noise.smooth(seed + 3, seconds * 0.23));
        spot[3] = Math.round(height);
    }

    /** @param move 1 = normal, 0 = standing still (cold): the waves flatten out, and with {@code dt} scaled by it they also stop running */
    private void waves(double time, float dt, float heat, float move) {
        float strength = (0.85f + 0.3f * Noise.smooth(seed + 4, time * 0.35)) * (1f + 0.8f * slosh.unrest()) * (1f + BOIL_HEIGHT * heat) * move;
        double speed = 1 + BOIL_SPEED * heat;
        java.util.Arrays.fill(waves, 0f);
        java.util.Arrays.fill(wavesFront, 0f);
        for (int w = 0; w < WAVE_LENGTH.length; w++) {
            // the speed drifts a little, so the three waves never meet the same way again
            phase[w] = (phase[w] + dt * pace * speed * WAVE_SPEED[w] * (1 + 0.35 * Noise.smooth(seed + 10 + w, time * 0.21))) % (2 * Math.PI);
            double k = 2 * Math.PI / WAVE_LENGTH[w];
            float height = WAVE_HEIGHT[w] * strength;
            for (int i = 0; i < ROWS; i++) {
                double at = k * (i - 27) - phase[w];
                waves[i] += 0.7f * height * (float) Math.sin(at);
                wavesFront[i] += height * (float) Math.sin(at + WAVE_DEPTH[w]);
            }
        }
    }

    private void layer(LiquidSurface s, float level, LiquidSurface below, float tilt, float bounce) {
        if (level - below.level() < 0.5f) {
            s.same(below);
        } else {
            surface(s, level, tilt, bounce);
        }
    }

    private int deck = -1;

    /**
     * One surface. With an ice lid: a surface in the lid is frozen (flat, no waves, no slosh); one below it moves and never reaches into
     * the lid.
     */
    private void surface(LiquidSurface s, float level, float tilt, float bounce) {
        if (deck < 0) {
            s.update(level, waves, wavesFront, tilt, bounce);
        } else if (level >= deck) {
            s.update(level, CALM, CALM, 0f, 0f);
        } else {
            s.update(Math.min(deck, level), waves, wavesFront, tilt, bounce);
            s.below(deck);
        }
    }

    private void pack(Levels l) {
        for (int i = 0; i < ROWS; i++) {
            columns[i] = pack(life.back[i], life.front[i], gold.back[i], gold.front[i]);
            columns[ROWS + i] = pack(trail.back[i], trail.front[i], preview.back[i], preview.front[i]);
            columns[2 * ROWS + i] = pack(line(l.line(), i, gold.front[i]), line(l.previewLine(), i, Math.max(gold.front[i], preview.front[i])), 0, 0);
        }
    }

    /** The line lies on the front of the glass like the front edge of a surface; right below the surface if it would be higher. */
    private static int line(float level, int i, int surface) {
        if (level <= 0f) {
            return 0;
        }
        float at = Math.min(level, LINE_MAX);
        float width = LiquidSurface.halfWidth(at);
        float u = (i - 27) / Math.max(1f, width);
        if (u * u > 1f) {
            return 0;
        }
        int row = Math.round(at - LiquidSurface.DEPTH * width / LiquidSurface.RADIUS * (float) Math.sqrt(1f - u * u));
        return Math.max(1, Math.min(row, surface - 1));
    }

    private static float pack(int a, int b, int c, int d) {
        return a + 64 * b + 4096 * c + 262144 * d;
    }

    float[] bubbles() {
        return bubbles.packed;
    }
}
