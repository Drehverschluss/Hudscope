package com.drehverschluss.hudscope.compat.runelessrpg;

import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.runelessrpg.api.RunelessApi;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Reads the mana from RunelessRPG's API (tested with 0.4.2 and 0.4.3). The only class with RunelessRPG types; used through
 * {@link RunelessSource}, which catches everything it throws.
 */
final class RunelessMana {
    private RunelessMana() {}

    /** @param displayApi RunelessRPG 0.4.3 or newer, older versions do not tell the debt limit */
    static HudState.Mana read(Player camera, boolean displayApi) {
        // the client only knows the mana of the local player
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            player = camera;
        }
        // 0 (unknown) and infinite: the orb uses the maximum mana
        double limit = displayApi ? RunelessApi.getDebtLimit(player) : 0;
        return new HudState.Mana(true, (float) RunelessApi.getMana(player), (float) RunelessApi.getMaxMana(player),
                Double.isFinite(limit) ? (float) limit : 0f, 0L, RunelessApi.getDisplayFactor());
    }

    /** Only with 0.4.3 or newer. Gives the display back only if no other mod took it over in the meantime. */
    static void externalDisplay(String modId, boolean external) {
        if (external) {
            RunelessApi.setExternalManaDisplay(modId);
        } else if (modId.equals(RunelessApi.getExternalManaDisplay())) {
            RunelessApi.setExternalManaDisplay(null);
        }
    }
}
