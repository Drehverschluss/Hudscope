package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Where the preview of the held food comes from (AppleSkin). Without one nothing blinks. */
public interface FoodSource {
    /** No AppleSkin: no preview. */
    FoodSource NONE = player -> HudState.FoodPreview.NONE;

    /** Values for this tick; must not throw. */
    HudState.FoodPreview read(Player player);
}
