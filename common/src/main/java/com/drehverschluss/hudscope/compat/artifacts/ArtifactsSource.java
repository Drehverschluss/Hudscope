package com.drehverschluss.hudscope.compat.artifacts;

import com.drehverschluss.hudscope.compat.ArtifactSource;
import com.drehverschluss.hudscope.compat.ModLink;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Entry to the Artifacts integration (artifacts on cooldown), without any Artifacts class itself. */
public final class ArtifactsSource implements ArtifactSource {
    private final ModLink link = new ModLink("Artifacts", "artifacts on cooldown are not shown");
    private ArtifactSource artifacts = player -> WornArtifacts.onCooldown(player);

    public ModLink link() {
        return link;
    }

    @Override
    public List<ItemStack> read(Player player) {
        return link.get(() -> artifacts.read(player), List.of());
    }
}
