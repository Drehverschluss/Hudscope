package com.drehverschluss.hudscope.hud.orb;

/**
 * The rising bubbles of one orb. Every run of a bubble gets a new place, size, speed and sway from an integer hash. A
 * bubble starts small at the bottom, rises, rests on the surface for a moment and pops. One that touches the glass on the
 * way up (always in a full orb, which has no surface) shrinks and is gone. The fuller the orb, the more bubbles. While the
 * liquid boils there are more and bigger ones, and drops splash up from the surface into the empty glass.
 */
final class Bubbles {
    static final int COUNT = 12;
    /** Drops splashing up while boiling, after the bubbles in {@link #packed}. */
    static final int SPLASHES = 4;
    /** Kinds: 1-3 in the liquid, 4-6 on the surface (diameter 3, 5, 7), 7 and 8 popping (small, big), 9 and 10 a splash (rising,
     *  falling with a second pixel above); 0 = none. */
    static final int ON_SURFACE = 3;
    static final int POP_SMALL = 7;
    static final int POP_BIG = 8;
    static final int SPLASH = 9;
    static final int SPLASH_FALLING = 10;
    /** From this heat on the liquid boils (simmering below, see OrbRenderer.SIMMER_HEAT): bigger bubbles and splashes. */
    private static final float BOILING = 0.35f;
    /** A splash leaves the surface at this speed (rows per second, plus up to the same again) and falls back with this gravity. */
    private static final float SPLASH_SPEED = 11f;
    private static final float SPLASH_GRAVITY = 70f;

    private static final float POP_SECONDS = 0.16f;

    private final int seed;
    private final Bubble[] bubbles = new Bubble[COUNT];
    private final Splash[] splashes = new Splash[SPLASHES];
    /** The input of the shader: column (0-54) + 64 * row + 4096 * kind; the bubbles, then the splashes. */
    final float[] packed = new float[COUNT + SPLASHES];
    private int runs;
    private int splashRuns;

    private static final class Splash {
        float wait;
        float column;
        float row;
        float speed;
        boolean flying;
    }

    private static final class Bubble {
        float wait;
        float column;
        float row;
        float speed;
        float sway;
        float swaySpeed;
        float age;
        float rest;
        float pop;
        int popKind;
        boolean floating;
        int size;
    }

    Bubbles(int seed) {
        this.seed = seed;
        for (int i = 0; i < COUNT; i++) {
            bubbles[i] = new Bubble();
            start(bubbles[i]);
            bubbles[i].wait = 5f * Noise.random(seed, 1000 + i);
        }
        for (int i = 0; i < SPLASHES; i++) {
            splashes[i] = new Splash();
            splashes[i].wait = Noise.random(seed, 2000 + i);
        }
    }

    private void start(Bubble b) {
        int run = runs++ * 8;
        b.wait = 0.2f + 2.8f * Noise.random(seed, run);
        b.column = 40f * Noise.random(seed, run + 1) - 20f;
        float size = Noise.random(seed, run + 2);
        float boiling = boiling();
        b.size = size < 0.5f - 0.35f * boiling ? 1 : size < 0.82f - 0.3f * boiling ? 2 : 3;
        b.speed = 4.5f + 5.5f * Noise.random(seed, run + 3) + b.size;
        b.sway = 0.6f + 1.2f * Noise.random(seed, run + 4);
        b.swaySpeed = 1.4f + 1.8f * Noise.random(seed, run + 5);
        b.rest = 0.25f + 1.3f * Noise.random(seed, run + 6);
        b.age = 0f;
        b.pop = 0f;
        b.floating = false;
        b.row = LiquidSurface.RADIUS - LiquidSurface.halfWidth(LiquidSurface.RADIUS + b.column) + 2f;
    }

    /** Heat of this frame, 0-1: more bubbles that start sooner, rise faster and pop sooner. */
    private float heat;
    /** Lowest row of the ice lid; bubbles pop below it. -1 = none. */
    private int ceiling = -1;

    /**
     * @param surface surface of the uppermost layer of the liquid
     * @param heat    0-1, simmering (up to 0.35) and boiling
     * @param ceiling lowest row of the ice lid, -1 = none
     * @param move    1 = normal, less in the cold: fewer bubbles (dt is already slower); 0 = none start, the others stay where they are
     */
    void update(float dt, LiquidSurface surface, float heat, int ceiling, float move) {
        this.heat = heat;
        this.ceiling = ceiling;
        int wanted = surface.level() < 6f ? 0 : Math.min(COUNT, 2 + (int) (surface.level() / 8f) + Math.round(heat * COUNT));
        wanted = Math.round(wanted * move);
        for (int i = 0; i < COUNT; i++) {
            packed[i] = step(bubbles[i], dt, i < wanted, surface);
        }
        float boiling = boiling();
        for (int i = 0; i < SPLASHES; i++) {
            packed[COUNT + i] = splash(splashes[i], dt, boiling, surface);
        }
    }

    /** 0 while calm or simmering, up to 1 at the full boil. */
    private float boiling() {
        return Math.max(0f, (heat - BOILING) / (1f - BOILING));
    }

    /**
     * One drop: waits (shorter the stronger it boils), jumps up from the surface where there is empty glass above it, falls back and
     * is gone when it reaches the surface again. Only while boiling and below an ice lid never.
     */
    private float splash(Splash s, float dt, float boiling, LiquidSurface surface) {
        if (!s.flying) {
            if (boiling <= 0f || ceiling >= 0 || surface.level() < 4f || surface.level() > LiquidSurface.ROWS - 8f) {
                return 0f;
            }
            s.wait -= dt * (0.4f + 1.6f * boiling);
            if (s.wait > 0f) {
                return 0f;
            }
            int run = splashRuns++ * 4;
            s.wait = 0.3f + 1.4f * Noise.random(seed + 5, run);
            float room = Math.max(0f, LiquidSurface.halfWidth(surface.level()) - 3f);
            s.column = Math.round((2f * Noise.random(seed + 5, run + 1) - 1f) * room);
            s.row = surface.back[Math.round(s.column) + 27];
            s.speed = SPLASH_SPEED * (0.6f + 0.4f * boiling) * (1f + Noise.random(seed + 5, run + 2));
            s.flying = true;
        }
        s.speed -= SPLASH_GRAVITY * dt;
        s.row += s.speed * dt;
        int column = Math.round(s.column);
        if (s.row < surface.back[column + 27] || s.row >= LiquidSurface.ROWS - 1 || Math.abs(column) > LiquidSurface.halfWidth(s.row) - 2f) {
            s.flying = false;
            return 0f;
        }
        return pack(s.column, s.row, s.speed < 0f ? SPLASH_FALLING : SPLASH);
    }

    private float step(Bubble b, float dt, boolean wanted, LiquidSurface surface) {
        if (heat > 0f && b.pop <= 0f) {
            return stepHot(b, dt, wanted, surface);
        }
        return stepCalm(b, dt, wanted, surface);
    }

    /** Boiling: everything runs faster, and a bubble waits even shorter before it starts. */
    private float stepHot(Bubble b, float dt, boolean wanted, LiquidSurface surface) {
        float result = stepCalm(b, dt * (1f + 1.6f * heat), wanted, surface);
        if (b.wait > 0f && wanted) {
            b.wait -= dt * 5f * heat;
        }
        return result;
    }

    private float stepCalm(Bubble b, float dt, boolean wanted, LiquidSurface surface) {
        if (b.pop > 0f) {
            b.pop -= dt;
            if (b.pop > 0f) {
                return pack(b.column, b.row, b.popKind);
            }
            start(b);
            return 0f;
        }
        if (b.wait > 0f) {
            if (wanted) {
                b.wait -= dt;
            }
            return 0f;
        }
        b.age += dt;
        int size = Math.min(b.size, 1 + (int) (b.age / 0.5f));
        float x = b.column + b.sway * (float) Math.sin(b.age * b.swaySpeed);
        if (b.row < LiquidSurface.RADIUS) { // the glass opens upwards: stay inside
            float room = Math.max(0f, LiquidSurface.halfWidth(b.row) - size - 2f);
            x = Math.max(-room, Math.min(room, x));
        }
        float top = surface.middle(Math.round(x));
        if (ceiling >= 0 && ceiling < top) { // under the ice lid: pop when reaching it
            b.row = Math.min(b.row + b.speed * dt, ceiling - size - 2f);
            if (b.row >= ceiling - size - 2f) {
                return pop(b, x, size == 1 ? POP_SMALL : POP_BIG);
            }
            return pack(x, b.row, size);
        }
        b.row = Math.min(b.row + b.speed * dt, top);
        if (b.row > LiquidSurface.RADIUS && touchesGlass(x, b.row, size)) {
            return pop(b, x, 1);
        }
        if (b.row < top - size - (b.floating ? 2f : 0f)) {
            b.floating = false;
            return pack(x, b.row, size);
        }
        if (b.age < 0.3f) { // the liquid is too low here
            start(b);
            return 0f;
        }
        b.floating = true;
        b.rest -= dt;
        return b.rest > 0f ? pack(x, b.row, size + ON_SURFACE) : pop(b, x, size == 1 ? POP_SMALL : POP_BIG);
    }

    private static float pop(Bubble b, float x, int kind) {
        b.column = x;
        b.pop = POP_SECONDS;
        b.popKind = kind;
        return pack(x, b.row, kind);
    }

    private static boolean touchesGlass(float x, float row, int size) {
        float y = row + 0.5f - LiquidSurface.RADIUS;
        float reach = LiquidSurface.RADIUS - size - 1f;
        return x * x + y * y > reach * reach;
    }

    static float pack(float column, float row, int kind) {
        int c = Math.max(0, Math.min(54, Math.round(column) + 27));
        int r = Math.max(0, Math.min(54, Math.round(row)));
        return c + 64 * r + 4096 * kind;
    }
}
