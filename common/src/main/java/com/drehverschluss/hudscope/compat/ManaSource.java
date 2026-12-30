package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/**
 * Where the mana orb gets its values (RunelessRPG, else Iron's Spells). Without one the right orb shows hunger. Debt is
 * reported as a negative {@link HudState.Mana#current()}, the "not enough mana" blink as
 * {@link HudState.Mana#insufficientAt()} ({@code Util.getMillis()} of the last event).
 */
public interface ManaSource {
    /** No mana mod: always absent. */
    ManaSource NONE = player -> HudState.Mana.ABSENT;

    /** Values for this tick; must not throw (return {@link HudState.Mana#ABSENT} on trouble). */
    HudState.Mana read(Player player);
}
