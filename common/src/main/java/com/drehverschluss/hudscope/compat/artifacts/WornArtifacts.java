package com.drehverschluss.hudscope.compat.artifacts;

import artifacts.Artifacts;
import artifacts.equipment.EquipmentHelper;
import artifacts.item.WearableArtifactItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The same artifacts as in the cooldown overlay of Artifacts (tested with 13.2.5), in the same order; none if its config turns it off. */
final class WornArtifacts {
    private WornArtifacts() {}

    static List<ItemStack> onCooldown(Player player) {
        if (!Artifacts.CONFIG.client.enableCooldownOverlay.get()) {
            return List.of();
        }
        List<ItemStack> found = new ArrayList<>();
        EquipmentHelper.iterateEquipment(player, stack -> {
            if (!stack.isEmpty() && stack.getItem() instanceof WearableArtifactItem && player.getCooldowns().isOnCooldown(stack.getItem())) {
                found.add(stack.copy());
            }
        });
        return List.copyOf(found);
    }
}
