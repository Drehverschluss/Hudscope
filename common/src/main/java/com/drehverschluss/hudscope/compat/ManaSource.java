package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the mana orb gets its values (RunelessRPG from phase 6). Without one the right orb shows hunger. */
public interface ManaSource {
    /** No mana mod: always absent. */
    ManaSource NONE = player -> HudState.Mana.ABSENT;

    /** Values for this tick; must not throw (return {@link HudState.Mana#ABSENT} on trouble). */
    HudState.Mana read(Player player);
}
