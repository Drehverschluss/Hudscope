package com.drehverschluss.hudscope.compat.appleskin;

import com.drehverschluss.hudscope.compat.FoodSource;
import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Entry to the AppleSkin integration (preview of the held food), without any AppleSkin class itself. */
public final class AppleSkinSource implements FoodSource {
    private final ModLink link = new ModLink("AppleSkin", "no preview of the held food");
    private FoodSource food;

    /** Only call this if AppleSkin is installed. */
    public AppleSkinSource() {
        link.run(() -> food = new AppleSkinFood());
    }

    @Override
    public HudState.FoodPreview read(Player player) {
        return link.get(() -> food.read(player), HudState.FoodPreview.NONE);
    }
}
