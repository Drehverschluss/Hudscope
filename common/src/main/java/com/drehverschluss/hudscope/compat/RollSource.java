package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the roll diamonds get their charges (Combat Roll from phase 6). Without one there are no diamonds. */
public interface RollSource {
    /** No Combat Roll: always absent. */
    RollSource NONE = player -> HudState.Roll.ABSENT;

    /** Values for this tick; must not throw. */
    HudState.Roll read(Player player);
}
