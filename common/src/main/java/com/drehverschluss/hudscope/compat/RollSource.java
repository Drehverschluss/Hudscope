package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the roll charges come from (Combat Roll). Without one there are none. */
public interface RollSource {
    /** No Combat Roll: always absent. */
    RollSource NONE = player -> HudState.Roll.ABSENT;

    /** Values for this tick; must not throw. */
    HudState.Roll read(Player player);

    /** Example charges for the layout editor, in the look of the source; must not throw. */
    default HudState.Roll example(int ready, int max, int elapsed, int total) {
        return HudState.Roll.ABSENT;
    }
}
