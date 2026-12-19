package com.drehverschluss.hudscope.theme;

import java.util.List;
import java.util.Locale;
import net.minecraft.util.Mth;

/**
 * A moving ornament of a theme ({@code "animations"} in the {@code theme.json}), drawn right after the belt or the orb frame it lies on: either
 * a strip of pictures shown one after the other without blending (steam), or one picture whose opacity goes up and down (the light of a lantern).
 * It runs on {@code Util.getMillis()} like the liquid. Read and checked by {@link ThemeManager}.
 *
 * @param file     the picture in the theme folder, without {@code .png}
 * @param pictures the pictures of the strip, each a texture of its own; one for a pulse
 * @param pulse    how the opacity changes; null: a strip
 * @param from     lowest opacity of a pulse
 * @param to       highest opacity of a pulse
 * @param time     how long one loop takes, in ms
 * @param start    how much later it starts, in ms
 * @param mirror   the picture is flipped (its place is not)
 */
public record ThemeAnimation(String file, List<Graphic> pictures, Pulse pulse, float from, float to, int time, int start, boolean mirror) {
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

    public ThemeAnimation {
        pictures = List.copyOf(pictures);
    }

    /** Where in its loop it is, 0 to below 1. */
    private float loop(long now) {
        return (float) Math.floorMod(now - start, (long) time) / time;
    }

    /** The picture to show; standing still ({@code theme.animations = false}) the first one. */
    public Graphic picture(long now, boolean running) {
        int count = pictures.size();
        return pictures.get(running && count > 1 ? Math.min(count - 1, (int) (loop(now) * count)) : 0);
    }

    /** Its opacity; a pulse that stands still shows the highest one. */
    public float alpha(long now, boolean running) {
        if (pulse == null) {
            return 1f;
        }
        return running ? Mth.lerp(pulse.level(loop(now)), from, to) : to;
    }

    /** For {@code /hudscope themes}: "steam (16 frames, 1.6 s)", "lantern_glow (flicker, 3.2 s)". */
    String describe() {
        String seconds = String.format(Locale.ROOT, "%.2f", time / 1000f).replaceAll("0$", "");
        return file + " (" + (pulse != null ? pulse.key() : pictures.size() + " frames") + ", " + seconds + " s)";
    }
}
