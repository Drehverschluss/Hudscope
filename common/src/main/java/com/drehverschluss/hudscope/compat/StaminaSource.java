package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the right ring gets the stamina (Paraglider, Icarus from phase 6). Without one the ring shows only air. */
public interface StaminaSource {
    /** No stamina mod: always absent. */
    StaminaSource NONE = player -> HudState.Stamina.ABSENT;

    /** Values for this tick; must not throw. */
    HudState.Stamina read(Player player);
}
