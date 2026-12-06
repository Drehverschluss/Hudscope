package com.drehverschluss.hudscope.hud.orb;

/**
 * How the liquid of one orb moves as a whole: two damped springs, driven by changes of the level, by turning the camera
 * and by jumping and landing ({@link PlayerMotion}). Both calm down within 1-2 seconds.
 * <ul>
 *     <li><b>tilt:</b> the surface leans to one side (rows at the glass, positive = higher on the right);</li>
 *     <li><b>bounce:</b> the middle goes up while the edges go down, and back.</li>
 * </ul>
 */
final class Slosh {
    /** Largest swing in rows. */
    static final float MAX_TILT = 6f;
    static final float MAX_BOUNCE = 3.5f;
    /** Share of the swing that is lost per second (as exponent): about 5 % is left after 1.5 s. */
    private static final float DAMPING = 2f;
    /** First swing in rows for a change of the whole orb; a hit of 5 % moves the surface by about 2 rows. */
    private static final float TILT_PER_LEVEL = 42f;
    private static final float BOUNCE_PER_LEVEL = 18f;
    /** Changes closer together than this belong to the same hit and push to the same side. */
    private static final float SAME_CHANGE_SECONDS = 0.2f;
    /** Slower changes per second are a steady flow (regeneration), not a hit. */
    private static final float STEADY_PER_SECOND = 0.3f;
    private static final float STEP_SECONDS = 0.008f;

    private final int seed;
    private final float tiltSpeed;
    private final float bounceSpeed;
    private float tilt;
    private float tiltVelocity;
    private float bounce;
    private float bounceVelocity;
    private float sinceChange = 1f;
    private int changes;
    private float side = 1f;

    /** @param pace speed of the springs, different for each orb so they do not move in step */
    Slosh(int seed, float pace) {
        this.seed = seed;
        tiltSpeed = 8.2f * pace;
        bounceSpeed = 11.6f * pace;
    }

    void reset() {
        tilt = 0f;
        tiltVelocity = 0f;
        bounce = 0f;
        bounceVelocity = 0f;
    }

    /**
     * @param change change of the level (0-1) since the last frame; a steady flow (regeneration) hardly moves the surface
     * @param lean   rows the surface leans while the camera turns
     * @param push   bounce from a jump or landing in this frame, in rows
     */
    void update(float dt, float change, float lean, float push) {
        sinceChange += dt;
        boolean sudden = Math.abs(change) > STEADY_PER_SECOND * dt;
        if (sudden) {
            if (sinceChange > SAME_CHANGE_SECONDS) {
                side = (Noise.hash(seed, changes++) & 1) == 0 ? 1f : -1f;
            }
            sinceChange = 0f;
        }
        if (change != 0f) {
            tiltVelocity += side * Math.abs(change) * TILT_PER_LEVEL * tiltSpeed;
            bounceVelocity += change * BOUNCE_PER_LEVEL * bounceSpeed;
        }
        bounceVelocity += push * bounceSpeed;
        tiltVelocity = clamp(tiltVelocity, MAX_TILT * 1.2f * tiltSpeed);
        bounceVelocity = clamp(bounceVelocity, MAX_BOUNCE * 1.2f * bounceSpeed);
        int steps = Math.max(1, (int) Math.ceil(dt / STEP_SECONDS));
        float h = dt / steps;
        for (int i = 0; i < steps; i++) {
            tiltVelocity += (tiltSpeed * tiltSpeed * (lean - tilt) - 2f * DAMPING * tiltVelocity) * h;
            tilt = clamp(tilt + tiltVelocity * h, MAX_TILT);
            bounceVelocity += (-bounceSpeed * bounceSpeed * bounce - 2f * DAMPING * bounceVelocity) * h;
            bounce = clamp(bounce + bounceVelocity * h, MAX_BOUNCE);
        }
    }

    float tilt() {
        return tilt;
    }

    float bounce() {
        return bounce;
    }

    /** 0-1, how much the liquid moves; the small waves grow with it. */
    float unrest() {
        float t = Math.abs(tilt) + Math.abs(tiltVelocity) / tiltSpeed;
        float b = Math.abs(bounce) + Math.abs(bounceVelocity) / bounceSpeed;
        return Math.min(1f, (t + b) / (MAX_TILT + MAX_BOUNCE));
    }

    private static float clamp(float v, float max) {
        return Math.max(-max, Math.min(max, v));
    }
}
