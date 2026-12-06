package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the roll charges in the belt come from (Combat Roll). Without one there are none. */
public interface RollSource {
    /** No Combat Roll: always absent. */
    RollSource NONE = player -> HudState.Roll.ABSENT;

    /** Values for this tick; must not throw. */
    HudState.Roll read(Player player);
}
