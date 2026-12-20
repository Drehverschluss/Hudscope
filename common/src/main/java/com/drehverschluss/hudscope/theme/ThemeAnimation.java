package com.drehverschluss.hudscope.theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.util.Mth;

/**
 * A moving ornament of a theme ({@code "animations"} in the {@code theme.json}), drawn right after the belt, the orb frame or the XP divider it
 * lies on: either a strip of pictures shown one after the other without blending (steam, a turning gear), one picture whose opacity goes up and
 * down (the light of a lantern), or a strip whose picture shows a value of the game (the needle of a gauge). Read and checked by
 * {@link ThemeManager}; {@code hud.AnimationClocks} knows how far each one is.
 *
 * @param file     the picture in the theme folder, without {@code .png}
 * @param pictures the pictures of the strip, each a texture of its own; one for a pulse
 * @param pulse    how the opacity changes; null: a strip
 * @param from     lowest opacity of a pulse
 * @param to       highest opacity of a pulse
 * @param time     how long one loop takes at normal speed, in ms; 0 for a value
 * @param start    how much later it starts, in ms
 * @param mirror   the picture is flipped (its place is not)
 * @param reverse  the strip runs backwards
 * @param clock    its own time, at a speed that changes ({@code "speed"}) or together with others ({@code "link"}); null: it runs on
 *                 {@code Util.getMillis()} like the liquid
 * @param value    the picture follows this value instead of the time; null: it does not
 * @param cells    the GUI pixels any of its pictures draws on
 */
public record ThemeAnimation(String file, List<Graphic> pictures, Pulse pulse, float from, float to, int time, int start, boolean mirror, boolean reverse,
        Clock clock, Value value, Cells cells) {
    /** Most pictures of a strip. */
    public static final int MAX_FRAMES = 64;
    /** Nothing changes faster than this, so nothing flashes: ms per picture of a strip, ms per loop of a pulse. */
    public static final int MIN_FRAME_TIME = 50;
    public static final int MIN_PULSE_TIME = 500;

    /** WAVE: calmly up and down, once per loop, from {@link #from} on. FLICKER: unsteady like a flame; it repeats after one loop too. */
    public enum Pulse {
        WAVE, FLICKER;

        static Pulse byName(String name) {
            for (Pulse p : values()) {
                if (p.key().equals(name)) {
                    return p;
                }
            }
            return null;
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** 0 to 1, the same at 0 and 1. */
        float level(float loop) {
            if (this == WAVE) {
                return 0.5f - 0.5f * Mth.cos(loop * Mth.TWO_PI);
            }
            float sum = 0f;
            for (float[] wave : FLAME) {
                sum += wave[1] * Mth.sin((wave[0] * loop + wave[2]) * Mth.TWO_PI);
            }
            return Mth.clamp(0.55f + 0.62f * sum, 0f, 1f);
        }

        /** Waves per loop (whole numbers, so it repeats), strength, shift. */
        private static final float[][] FLAME = {{1, 0.30f, 0.62f}, {2, 0.22f, 0.24f}, {3, 0.26f, 0.85f}, {5, 0.18f, 0.09f}, {8, 0.14f, 0.94f}};
    }

    /**
     * How fast a clock runs, as factors on the normal speed.
     *
     * @param movement the speed follows the movement of the player; else it is always {@code walk} (1)
     * @param wobble   the speed calmly changes by up to this share, 0 to below 1
     */
    public record Speed(boolean movement, float still, float sneak, float walk, float sprint, float wobble) {
        public static final float STILL = 0.6f;
        public static final float SNEAK = 0.8f;
        public static final float WALK = 1f;
        public static final float SPRINT = 2f;
        public static final float MAX = 4f;
        public static final float MAX_WOBBLE = 0.9f;
        /** Always the normal speed: entries that are only linked. */
        static final Speed STEADY = new Speed(false, STILL, SNEAK, WALK, SPRINT, 0f);

        /** The fastest level, without the wobble. */
        float fastest() {
            return movement ? Math.max(Math.max(still, sneak), Math.max(walk, sprint)) : WALK;
        }

        String describe() {
            List<String> parts = new ArrayList<>();
            if (movement) {
                parts.add("speed by movement " + show(still) + "/" + show(sneak) + "/" + show(walk) + "/" + show(sprint));
            }
            if (wobble > 0f) {
                parts.add("wobble " + show(wobble));
            }
            return String.join(", ", parts);
        }
    }

    /**
     * The time of one animation or of all with the same {@code "link"}.
     *
     * @param key   names it over a reload of the resources
     * @param limit the speed never gets higher, so no picture is shown for less than {@link #MIN_FRAME_TIME}
     */
    public record Clock(String key, Speed speed, float limit) {}

    /** A value of the player, smoothed and interpolated between two ticks like everything the HUD shows. */
    public enum Source {
        /** Body temperature of Cold Sweat, -150 to 150. */
        TEMPERATURE,
        /** In percent, 0 to 100. */
        HEALTH, MANA, HUNGER, AIR;

        static Source byName(String name) {
            for (Source s : values()) {
                if (s.key().equals(name)) {
                    return s;
                }
            }
            return null;
        }

        String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param source the value; null: one this version does not know, it counts as missing
     * @param from   the value of the first picture
     * @param to     the value of the last picture (may be lower than {@code from})
     * @param below  at this value and below it the picture shakes; null: never
     * @param above  at this value and above it
     */
    public record Value(Source source, float from, float to, Float below, Float above) {
        /** The picture for a value; NaN (nothing delivers it): the middle. */
        public int picture(float value, int count) {
            float share = Float.isNaN(value) ? 0.5f : Mth.clamp((value - from) / (to - from), 0f, 1f);
            return Math.round(share * (count - 1));
        }

        public boolean shakes(float value) {
            return below != null && value <= below || above != null && value >= above;
        }

        String describe() {
            String shake = below == null && above == null ? "" : ", shake" + (below != null ? " below " + show(below) : "") + (above != null ? " above " + show(above) : "");
            return (source != null ? source.key() : "unknown value") + " " + show(from) + " to " + show(to) + shake;
        }
    }

    public ThemeAnimation {
        pictures = List.copyOf(pictures);
    }

    /** The fastest its clock may run. */
    float limit() {
        return pulse != null ? (float) time / MIN_PULSE_TIME : (float) time / (pictures.size() * MIN_FRAME_TIME);
    }

    ThemeAnimation with(Clock clock) {
        return new ThemeAnimation(file, pictures, pulse, from, to, time, start, mirror, reverse, clock, value, cells);
    }

    /** Where in its loop it is, 0 to below 1. @param now ms on its clock */
    private float loop(double now) {
        double at = now - start;
        return (float) (at - Math.floor(at / time) * time) / time;
    }

    /** The picture to show; standing still ({@code theme.animations = false}) the first one. Not for a value. */
    public Graphic picture(double now, boolean running) {
        int count = pictures.size();
        if (!running || count == 1) {
            return pictures.get(0);
        }
        int at = Math.min(count - 1, (int) (loop(now) * count));
        return pictures.get(reverse ? count - 1 - at : at);
    }

    /** Its opacity; a pulse that stands still shows the highest one. */
    public float alpha(double now, boolean running) {
        if (pulse == null) {
            return 1f;
        }
        return running ? Mth.lerp(pulse.level(loop(now)), from, to) : to;
    }

    /** For {@code /hudscope themes}: "steam (16 frames, 1.6 s)", "lantern_glow (flicker, 3.2 s)", "needle (49 frames, temperature -150 to 150)". */
    String describe(String link, Speed speed) {
        List<String> parts = new ArrayList<>();
        parts.add(pulse != null ? pulse.key() : pictures.size() + " frames");
        if (value != null) {
            parts.add(value.describe());
        } else {
            parts.add(String.format(Locale.ROOT, "%.2f", time / 1000f).replaceAll("0$", "") + " s");
        }
        if (speed != null && !speed.describe().isEmpty()) {
            parts.add(speed.describe());
        }
        if (link != null) {
            parts.add("link " + link);
        }
        if (reverse) {
            parts.add("reverse");
        }
        return file + " (" + String.join(", ", parts) + ")";
    }

    /** "1", "0.35", "-150". */
    static String show(float number) {
        return number == Math.rint(number) ? String.valueOf((long) number) : String.valueOf(number);
    }
}
