package com.drehverschluss.hudscope.compat.paraglider;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import tictim.paraglider.api.stamina.Stamina;

/**
 * Reads the stamina from Paraglider's API (tested with 21.1.5). Between two sync packets Paraglider itself adds its
 * {@code staminaDelta} on the client every tick, so the value is smooth once it is blended between the ticks.
 */
final class ParagliderStamina {
    private ParagliderStamina() {}

    static HudState.Stamina read(Player camera) {
        Player player = Minecraft.getInstance().player;
        Stamina stamina = Stamina.get(player != null ? player : camera);
        double max = stamina.maxStamina();
        // another mod replaced the stamina and does not want it shown
        if (!stamina.renderStaminaWheel() || !(max > 0)) {
            return HudState.Stamina.ABSENT;
        }
        return new HudState.Stamina(HudState.Stamina.Kind.BODY, (float) stamina.stamina(), (float) max, stamina.isDepleted());
    }
}
