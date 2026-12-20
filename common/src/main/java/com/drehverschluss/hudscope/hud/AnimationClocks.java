package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.orb.Noise;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.Theme;
import com.drehverschluss.hudscope.theme.ThemeAnimation;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.util.Mth;

/**
 * How far the animations of the theme are that do not simply run on the real time: their own clocks, which run faster and slower with the
 * movement of the player and add up what has passed, and the smoothed values of the game some of them show. Moved on once per frame
 * ({@link #update}), before anything is drawn, from {@code Util.getMillis()}; so everything in a frame agrees, and if that time stands still, they
 * do too. Render thread only.
 */
public final class AnimationClocks {
    /** Time constant of a change of speed: about 95 % after three times this. */
    private static final float SPEED_SECONDS = 0.5f;
    /** The same for a value that is shown. */
    private static final float VALUE_SECONDS = 0.25f;
    /** A value this close is reached. */
    private static final float VALUE_REACHED = 0.05f;
    /** Longer gaps between two frames (the HUD was not drawn) count as this much. */
    private static final float MAX_STEP = 0.25f;
    /** The speed of {@code "wobble"} passes a new random value every so many ms, a second, weaker wave more often. */
    private static final double WOBBLE_MS = 2600;
    private static final double WOBBLE_FINE_MS = 1100;
    /** A shaking picture may change after this time. */
    private static final long SHAKE_MS = 60;

    private static final class Clock {
        double time;
        float speed;
        boolean started;
    }

    private static final Map<String, Clock> CLOCKS = new HashMap<>();
    private static final Map<ThemeAnimation.Source, Float> VALUES = new EnumMap<>(ThemeAnimation.Source.class);
    private static long now;

    private AnimationClocks() {}

    /** Every frame, before the HUD is drawn. */
    public static void update(Theme theme, HudState s) {
        long last = now;
        now = Util.getMillis();
        float dt = last == 0 ? 0f : Mth.clamp((now - last) / 1000f, 0f, MAX_STEP);
        for (ThemeAnimation.Clock c : theme.clocks()) {
            Clock clock = CLOCKS.computeIfAbsent(c.key(), k -> new Clock());
            float target = speed(c.speed(), s.movement());
            if (!clock.started) {
                clock.started = true;
                clock.speed = target;
            } else {
                clock.speed += (target - clock.speed) * smooth(dt, SPEED_SECONDS);
            }
            clock.time += dt * 1000.0 * Math.min(c.limit(), clock.speed * (1f + c.speed().wobble() * wobble(c.key().hashCode())));
        }
        if (theme.showsValues()) {
            for (ThemeAnimation.Source source : ThemeAnimation.Source.values()) {
                float target = value(source, s);
                Float shown = VALUES.get(source);
                // the last bit at once: else it never quite gets there, and a limit of "shake" that is the value itself is never reached
                boolean there = shown == null || shown.isNaN() || Float.isNaN(target) || Math.abs(target - shown) < VALUE_REACHED;
                VALUES.put(source, there ? target : shown + (target - shown) * smooth(dt, VALUE_SECONDS));
            }
        }
    }

    private static float smooth(float dt, float seconds) {
        return 1f - (float) Math.exp(-dt / seconds);
    }

    private static float speed(ThemeAnimation.Speed speed, HudState.Movement movement) {
        if (!speed.movement()) {
            return speed.walk();
        }
        return switch (movement) {
            case STILL -> speed.still();
            case SNEAK -> speed.sneak();
            case WALK -> speed.walk();
            case SPRINT -> speed.sprint();
        };
    }

    /** -1 to 1, from the time alone: the same moment always gives the same. */
    private static float wobble(int seed) {
        return 0.7f * Noise.smooth(seed, now / WOBBLE_MS) + 0.3f * Noise.smooth(seed + 1, now / WOBBLE_FINE_MS);
    }

    /** NaN: nothing delivers it. */
    private static float value(ThemeAnimation.Source source, HudState s) {
        return switch (source) {
            case TEMPERATURE -> s.temperature().present() ? s.temperature().body() : Float.NaN;
            case HEALTH -> percent(s.health(), s.maxHealth());
            case MANA -> s.mana().present() ? percent(s.mana().current(), s.mana().max()) : Float.NaN;
            case HUNGER -> percent(s.food(), 20f);
            case AIR -> percent(s.air(), s.maxAir());
        };
    }

    private static float percent(float value, float max) {
        return 100f * Mth.clamp(value / Math.max(1f, max), 0f, 1f);
    }

    /** The ms on the clock of this animation. */
    static double time(ThemeAnimation a) {
        if (a.clock() == null) {
            return now;
        }
        Clock clock = CLOCKS.get(a.clock().key());
        return clock != null ? clock.time : 0;
    }

    /** The picture of an animation in this frame; a value is also followed while the animations stand still, then without shaking. */
    static Graphic picture(ThemeAnimation a, boolean running) {
        ThemeAnimation.Value value = a.value();
        if (value == null) {
            return a.picture(time(a), running);
        }
        float shown = value.source() != null ? VALUES.getOrDefault(value.source(), Float.NaN) : Float.NaN;
        int count = a.pictures().size();
        int picture = value.picture(shown, count);
        if (running && value.shakes(shown)) {
            // one picture back, none or one on, in an uneven order
            int step = (int) (Noise.random(a.file().hashCode(), (int) (now / SHAKE_MS)) * 3f) - 1;
            picture = Mth.clamp(picture + step, 0, count - 1);
        }
        return a.pictures().get(picture);
    }

    /** All clocks start anew (for tests: the same start gives the same pictures). */
    public static void reset() {
        CLOCKS.clear();
        VALUES.clear();
        now = 0;
    }
}
