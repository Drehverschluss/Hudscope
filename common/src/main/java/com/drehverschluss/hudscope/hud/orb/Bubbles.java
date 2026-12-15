package com.drehverschluss.hudscope.hud.orb;

/**
 * The rising bubbles of one orb. Every run of a bubble gets a new place, size, speed and sway from an integer hash. A
 * bubble starts small at the bottom, rises, rests on the surface for a moment and pops. One that touches the glass on the
 * way up (always in a full orb, which has no surface) shrinks and is gone. The fuller the orb, the more bubbles.
 */
final class Bubbles {
    static final int COUNT = 9;
    /** Kinds: 1-3 in the liquid, 4-6 on the surface (diameter 3, 5, 7), 7 and 8 popping (small, big); 0 = none. */
    static final int ON_SURFACE = 3;
    static final int POP_SMALL = 7;
    static final int POP_BIG = 8;

    private static final float POP_SECONDS = 0.16f;

    private final int seed;
    private final Bubble[] bubbles = new Bubble[COUNT];
    /** The input of the shader: column (0-54) + 64 * row + 4096 * kind. */
    final float[] packed = new float[COUNT];
    private int runs;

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
    }

    private void start(Bubble b) {
        int run = runs++ * 8;
        b.wait = 0.2f + 2.8f * Noise.random(seed, run);
        b.column = 40f * Noise.random(seed, run + 1) - 20f;
        float size = Noise.random(seed, run + 2);
        b.size = size < 0.5f ? 1 : size < 0.82f ? 2 : 3;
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
     */
    void update(float dt, LiquidSurface surface, float heat, int ceiling) {
        this.heat = heat;
        this.ceiling = ceiling;
        int wanted = surface.level() < 6f ? 0 : Math.min(COUNT, 2 + (int) (surface.level() / 8f) + Math.round(heat * COUNT));
        for (int i = 0; i < COUNT; i++) {
            packed[i] = step(bubbles[i], dt, i < wanted, surface);
        }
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
