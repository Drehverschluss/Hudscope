package com.drehverschluss.hudscope.compat.spellengine;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/**
 * Entry to the Spell Engine integration, without any Spell Engine class itself. {@link SpellEngineSkills} reads internals of
 * Spell Engine that may change with any version. After an error the skill row stays empty and Spell Engine's own HUD is shown
 * again, so the player still sees the spells.
 */
public final class SpellEngineSource implements SkillSource {
    private final ModLink link = new ModLink("Spell Engine", "the skill row stays empty, Spell Engine shows its own spell hotbar");
    private SkillSource skills;

    /** Only call this if Spell Engine is installed. */
    public SpellEngineSource() {
        link.run(() -> skills = new SpellEngineSkills());
    }

    public ModLink link() {
        return link;
    }

    @Override
    public HudState.Skills read(Player player) {
        return link.get(() -> skills.read(player), HudState.Skills.EMPTY_ROW);
    }

    @Override
    public float cooldown(HudState.Skills state, int slot, float partialTick) {
        return link.get(() -> skills.cooldown(state, slot, partialTick), 0f);
    }
}
