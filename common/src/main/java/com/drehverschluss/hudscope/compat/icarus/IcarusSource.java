package com.drehverschluss.hudscope.compat.icarus;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.StaminaSource;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/** Entry to the Icarus integration (stamina ring while flying with wings), without any Icarus class itself. */
public final class IcarusSource implements StaminaSource {
    private final ModLink link = new ModLink("Icarus", "the ring does not show the stamina of the wings");
    private StaminaSource stamina = player -> IcarusStamina.read(player);

    @Override
    public HudState.Stamina read(Player player) {
        return link.get(() -> stamina.read(player), HudState.Stamina.ABSENT);
    }
}
