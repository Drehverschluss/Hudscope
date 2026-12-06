package com.drehverschluss.hudscope.compat.paraglider;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.StaminaSource;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Entry to the Paraglider integration (stamina ring), without any Paraglider class itself. */
public final class ParagliderSource implements StaminaSource {
    private final ModLink link = new ModLink("Paraglider", "the ring does not show its stamina, Paraglider shows its own wheel");
    private StaminaSource stamina = player -> ParagliderStamina.read(player);

    public ModLink link() {
        return link;
    }

    @Override
    public HudState.Stamina read(Player player) {
        return link.get(() -> stamina.read(player), HudState.Stamina.ABSENT);
    }
}
