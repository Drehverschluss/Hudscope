package com.drehverschluss.hudscope.compat.irons;

import com.drehverschluss.hudscope.state.HudState;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;

/** Reads the mana of the local player from Iron's Spells (tested with 3.16.4). Used through {@link IronsSource}, which catches everything it throws. */
final class IronsMana {
    private static final Holder<Attribute> MAX_MANA =
            BuiltInRegistries.ATTRIBUTE.getHolder(ResourceLocation.fromNamespaceAndPath(IronsSource.MOD_ID, "max_mana")).orElseThrow();

    private IronsMana() {}

    static HudState.Mana read(Player camera) {
        // the client only knows the mana of the local player
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            player = camera;
        }
        // whole numbers like in Iron's own bar
        return new HudState.Mana(true, ClientMagicData.getPlayerMana(), (int) player.getAttributeValue(MAX_MANA));
    }
}
