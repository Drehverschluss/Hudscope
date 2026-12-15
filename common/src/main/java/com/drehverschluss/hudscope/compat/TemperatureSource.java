package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the health orb gets the body temperature (Cold Sweat). Without one the orb shows no ice or heat and there is no readout. */
public interface TemperatureSource {
    /** No temperature mod: always absent. */
    TemperatureSource NONE = player -> HudState.Temperature.ABSENT;

    /** Values for this tick (called once per client tick); must not throw. */
    HudState.Temperature read(Player player);
}
