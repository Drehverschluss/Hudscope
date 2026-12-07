package com.drehverschluss.hudscope.state;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/**
 * Example effects for the preview of the config screen. While they are on, the HUD shows them instead of the effects of the player. They
 * are only drawn: neither the player nor the server ever gets them. Their time runs, also while the game is paused, and starts again.
 */
public final class SampleEffects {
    private static final int MINUTE = 1200;
    private static final int MS_PER_TICK = 50;

    /** @param left remaining ticks at the start, @param full whole duration, -1: infinite */
    private record Sample(Holder<MobEffect> effect, int level, int left, int full, boolean ambient, boolean icon) {
        Sample(Holder<MobEffect> effect, int level, int left, int full) {
            this(effect, level, left, full, false, true);
        }
    }

    /** One of a beacon, one without an icon in the vanilla HUD, two infinite ones; 9 good ones for three rows. */
    private static final List<Sample> SAMPLES = List.of(
            new Sample(MobEffects.NIGHT_VISION, 1, -1, -1),
            new Sample(MobEffects.MOVEMENT_SPEED, 2, 5 * MINUTE, 8 * MINUTE),
            new Sample(MobEffects.DAMAGE_BOOST, 1, MINUTE + 300, 3 * MINUTE),
            new Sample(MobEffects.FIRE_RESISTANCE, 1, 12 * MINUTE + 680, 16 * MINUTE),
            new Sample(MobEffects.REGENERATION, 3, 440, 900),
            new Sample(MobEffects.DIG_SPEED, 2, 260, 340, true, true),
            new Sample(MobEffects.LUCK, 1, 4 * MINUTE, 5 * MINUTE, false, false),
            new Sample(MobEffects.JUMP, 1, 2 * MINUTE, 3 * MINUTE),
            new Sample(MobEffects.WATER_BREATHING, 1, 7 * MINUTE, 8 * MINUTE),
            new Sample(MobEffects.POISON, 1, 380, 900),
            new Sample(MobEffects.MOVEMENT_SLOWDOWN, 4, 700, MINUTE),
            new Sample(MobEffects.WEAKNESS, 1, MINUTE, 90 * 20),
            new Sample(MobEffects.UNLUCK, 1, -1, -1),
            new Sample(MobEffects.GLOWING, 1, 500, MINUTE),
            new Sample(MobEffects.BAD_OMEN, 2, 80 * MINUTE, 100 * MINUTE));

    private static boolean on;
    private static long startedAt;

    private SampleEffects() {}

    public static boolean on() {
        return on;
    }

    public static void set(boolean show) {
        if (on != show) {
            on = show;
            startedAt = Util.getMillis();
            StateCollector.refresh();
        }
    }

    static List<ActiveEffects.Source> read() {
        int passed = (int) ((Util.getMillis() - startedAt) / MS_PER_TICK);
        List<ActiveEffects.Source> effects = new ArrayList<>();
        for (Sample s : SAMPLES) {
            int left = s.full < 0 ? MobEffectInstance.INFINITE_DURATION : s.full - (s.full - s.left + passed) % s.full;
            effects.add(new ActiveEffects.Source(new MobEffectInstance(s.effect, left, s.level - 1, s.ambient, false, s.icon), Math.max(0, s.full)));
        }
        return effects;
    }
}
