package com.drehverschluss.hudscope.compat.icarus;

import com.drehverschluss.hudscope.state.HudState;
import dev.cammiescorner.icarus.util.IcarusHelper;
import dev.cammiescorner.icarus.util.StaminaProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/** Reads the stamina of the wings from Icarus (tested with 4.8.1), under the same conditions as its own bar, but only in flight. */
final class IcarusStamina {
    private IcarusStamina() {}

    static HudState.Stamina read(Player camera) {
        // Icarus syncs the stamina of the local player only
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            player = camera;
        }
        if (!player.isFallFlying() || !(player instanceof StaminaProvider wings) || !IcarusHelper.hasWings(player)
                || !IcarusHelper.getConfigValues(player).useStaminaForFlight()) {
            return HudState.Stamina.ABSENT;
        }
        float max = wings.icarus$getMaxStamina();
        return max > 0f ? new HudState.Stamina(HudState.Stamina.Kind.WINGS, Math.clamp(wings.icarus$getStamina(), 0f, max), max, false)
                : HudState.Stamina.ABSENT;
    }
}
