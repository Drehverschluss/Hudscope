package com.drehverschluss.hudscope.compat;

import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The worn artifacts that are on cooldown (Artifacts). Read once per client tick. */
@FunctionalInterface
public interface ArtifactSource {
    ArtifactSource NONE = player -> List.of();

    List<ItemStack> read(Player player);
}
