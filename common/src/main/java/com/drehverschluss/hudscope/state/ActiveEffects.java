package com.drehverschluss.hudscope.state;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.Side;
import com.drehverschluss.hudscope.platform.ClientServices;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

/** Reads the status effects of the player that may be shown above the orbs. */
final class ActiveEffects {
    private ActiveEffects() {}

    /** @param fullTicks whole duration, 0: unknown */
    record Source(MobEffectInstance instance, int fullTicks) {}

    private static List<Source> sources(Player player) {
        return SampleEffects.on() ? SampleEffects.read() : player.getActiveEffects().stream().map(instance -> new Source(instance, 0)).toList();
    }

    static List<HudState.Effect> read(Player player) {
        List<HudState.Effect> effects = new ArrayList<>();
        for (Source source : sources(player)) {
            MobEffectInstance instance = source.instance;
            if (!hidden(instance.getEffect()) && (instance.showIcon() || HudscopeConfig.showHiddenEffects())
                    && ClientServices.HUD.isEffectVisible(instance)) {
                effects.add(new HudState.Effect(instance, left(instance.getEffect().value().getCategory()), instance.getAmplifier() + 1,
                        instance.isInfiniteDuration() ? -1 : instance.getDuration(), instance.isAmbient(), source.fullTicks));
            }
        }
        return List.copyOf(effects);
    }

    /** Listed in {@code hiddenEffects}. */
    static boolean hidden(Holder<MobEffect> effect) {
        return !HudscopeConfig.hiddenEffects().isEmpty() && HudscopeConfig.hiddenEffects().stream().anyMatch(effect::is);
    }

    private static boolean left(MobEffectCategory category) {
        return switch (category) {
            case BENEFICIAL -> true;
            case HARMFUL -> false;
            case NEUTRAL -> HudscopeConfig.neutralEffectsSide() == Side.LEFT;
        };
    }
}
