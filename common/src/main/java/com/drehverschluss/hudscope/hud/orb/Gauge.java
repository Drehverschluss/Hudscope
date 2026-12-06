package com.drehverschluss.hudscope.hud.orb;

/**
 * Animated level of one orb or groove (0-1), driven by the real time of the renderer, not by ticks:
 * <ul>
 *     <li><b>slosh:</b> the shown level moves towards the real one within a short time instead of jumping;</li>
 *     <li><b>damage trail:</b> when the level drops, the lost part stays where it was for {@link #HOLD_MS} and then
 *     drains down to the shown level; refreshed by every further drop. Rising (healing) never leaves a trail.</li>
 * </ul>
 * A gauge snaps to the real value when it starts, when what it shows changes ({@code kind}) or after a pause (the HUD
 * was not drawn).
 */
final class Gauge {
    /** Time constant of the slosh: about 95 % of a change is shown after 3 * TAU. */
    static final float TAU_SECONDS = 0.09f;
    static final long HOLD_MS = 450;
    /** Minimum drain speed of the trail (share of the orb per second); big trails drain faster at first. */
    static final float TRAIL_MIN_SPEED = 0.6f;
    static final float TRAIL_SPEED_FACTOR = 3.5f;
    /** Longer gaps between two frames count as a pause: snap instead of sloshing from an old value. */
    static final long PAUSE_MS = 500;

    private float shown;
    private float trail;
    private float lastTarget;
    private float change;
    private long holdUntil;
    private long lastFrame;
    private Object kind;
    private boolean started;

    /**
     * @param target real level 0-1
     * @param now    {@code Util.getMillis()} of this frame
     * @param trailOn damage trail wanted (config)
     * @param kind   what the gauge shows (e.g. mana or hunger); a change snaps
     */
    void update(float target, long now, boolean trailOn, Object kind) {
        target = clamp(target);
        long gap = now - lastFrame;
        if (!started || gap > PAUSE_MS || gap < 0 || !kind.equals(this.kind)) {
            shown = target;
            trail = target;
            lastTarget = target;
            change = 0f;
            holdUntil = 0;
            lastFrame = now;
            this.kind = kind;
            started = true;
            return;
        }
        float dt = gap / 1000f;
        lastFrame = now;

        if (target < lastTarget - 1e-4f) {
            // a drop: the trail stays at the highest level seen and waits
            trail = Math.max(trail, shown);
            holdUntil = now + HOLD_MS;
        }
        change = target - lastTarget;
        lastTarget = target;

        float k = 1f - (float) Math.exp(-dt / TAU_SECONDS);
        shown += (target - shown) * k;
        if (Math.abs(target - shown) < 5e-4f) {
            shown = target;
        }

        if (!trailOn) {
            trail = shown;
        } else if (now >= holdUntil && trail > shown) {
            float speed = Math.max(TRAIL_MIN_SPEED, (trail - shown) * TRAIL_SPEED_FACTOR);
            trail = Math.max(shown, trail - speed * dt);
        }
        trail = Math.max(trail, shown);
    }

    float shown() {
        return shown;
    }

    /** Change of the real level since the last frame; 0 when the gauge snapped. */
    float change() {
        return change;
    }

    float trail() {
        return trail;
    }

    private static float clamp(float v) {
        return Float.isNaN(v) ? 0f : Math.max(0f, Math.min(1f, v));
    }
}
