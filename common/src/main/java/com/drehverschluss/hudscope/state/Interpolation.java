package com.drehverschluss.hudscope.state;

import net.minecraft.util.Mth;

/**
 * Blends two tick states for one frame: numbers that change smoothly (health, food, air, XP progress, mana ...) move
 * linearly from the previous to the current tick; everything else (items, modes, levels) is taken from the current
 * tick. Animations with their own time (slosh, damage trail, pulse) run in the orb renderer ({@code hud.orb.Gauge}).
 */
public final class Interpolation {
    private Interpolation() {}

    public static HudState between(HudState from, HudState to, float t) {
        if (from == to || from == null || t >= 1f) {
            return to;
        }
        float k = Mth.clamp(t, 0f, 1f);
        boolean sameLevel = from.xpLevel() == to.xpLevel();
        return new HudState(to.gameMode(), to.creativeLayout(),
                lerp(k, from.health(), to.health()), lerp(k, from.maxHealth(), to.maxHealth()), lerp(k, from.absorption(), to.absorption()),
                to.heart(), to.hardcore(),
                lerp(k, from.food(), to.food()), lerp(k, from.saturation(), to.saturation()), lerp(k, from.exhaustion(), to.exhaustion()),
                to.hungerEffect(),
                lerp(k, from.air(), to.air()), to.maxAir(), to.airShown(),
                to.armor(), to.toughness(),
                sameLevel ? lerp(k, from.xpProgress(), to.xpProgress()) : to.xpProgress(), to.xpLevel(), to.xpShown(),
                to.hotbar(), to.selected(), to.offhand(),
                vehicle(k, from.vehicle(), to.vehicle()), mana(k, from.mana(), to.mana()), stamina(k, from.stamina(), to.stamina()),
                roll(k, from.roll(), to.roll()), to.skills(), to.preview(), to.resources(), to.effects(), to.artifacts(),
                from.temperature().blend(to.temperature(), k), to.movement());
    }

    private static float lerp(float k, float a, float b) {
        return a + (b - a) * k;
    }

    private static HudState.Vehicle vehicle(float k, HudState.Vehicle a, HudState.Vehicle b) {
        if (a.healthShown() != b.healthShown() || a.jumpShown() != b.jumpShown()) {
            return b;
        }
        return new HudState.Vehicle(b.healthShown(), lerp(k, a.health(), b.health()), lerp(k, a.maxHealth(), b.maxHealth()),
                b.jumpShown(), lerp(k, a.jumpScale(), b.jumpScale()), b.jumpCooldown());
    }

    private static HudState.Mana mana(float k, HudState.Mana a, HudState.Mana b) {
        if (a.present() != b.present()) {
            return b;
        }
        return new HudState.Mana(b.present(), lerp(k, a.current(), b.current()), lerp(k, a.max(), b.max()), b.debtLimit(), b.insufficientAt(),
                b.displayFactor());
    }

    private static HudState.Stamina stamina(float k, HudState.Stamina a, HudState.Stamina b) {
        if (a.kind() != b.kind()) {
            return b;
        }
        return new HudState.Stamina(b.kind(), lerp(k, a.current(), b.current()), lerp(k, a.max(), b.max()), b.depleted());
    }

    /**
     * The whole ticks of Combat Roll, carried on into the next one at the speed of the last one. Not one tick behind like the
     * other values, so the arrow is full exactly when the charge is ready.
     */
    private static HudState.Roll roll(float k, HudState.Roll a, HudState.Roll b) {
        if (a.present() != b.present() || a.available() != b.available() || b.available() >= b.max()) {
            return b;
        }
        return b.withElapsed(b.elapsed() + Math.max(0f, b.elapsed() - a.elapsed()) * k);
    }
}
