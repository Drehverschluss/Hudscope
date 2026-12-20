package com.drehverschluss.hudscope.hud.orb;

/** Integer hash and slow noise for the liquid and the animations of a theme: no tables and no period, so nothing repeats visibly. */
public final class Noise {
    private Noise() {}

    public static int hash(int seed, int n) {
        int h = seed * 0x9E3779B1 + n * 0x85EBCA77;
        h = (h ^ h >>> 15) * 0xC2B2AE3D;
        h = (h ^ h >>> 13) * 0x27D4EB2F;
        return h ^ h >>> 16;
    }

    /** 0 (inclusive) to 1 (exclusive). */
    public static float random(int seed, int n) {
        return (hash(seed, n) >>> 8) / 16777216f;
    }

    /** Smooth noise from -1 to 1 that passes one random value per unit of {@code t}. */
    public static float smooth(int seed, double t) {
        int i = (int) Math.floor(t);
        float f = (float) (t - i);
        f = f * f * (3f - 2f * f);
        float a = random(seed, i);
        return 2f * (a + (random(seed, i + 1) - a) * f) - 1f;
    }
}
