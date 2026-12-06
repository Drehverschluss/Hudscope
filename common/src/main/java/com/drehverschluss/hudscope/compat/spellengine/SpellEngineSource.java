package com.drehverschluss.hudscope.compat.spellengine;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/**
 * Entry to the Spell Engine integration, without any Spell Engine class itself. {@link SpellEngineSkills} reads internals of
 * Spell Engine that may change with any version: the first exception or missing class switches the integration off until the
 * game is restarted (one warning in the log), the skill row then stays empty.
 */
public final class SpellEngineSource implements SkillSource {
    private SkillSource skills;

    /** Only call this if Spell Engine is installed. */
    public SpellEngineSource() {
        try {
            skills = new SpellEngineSkills();
        } catch (RuntimeException | LinkageError e) {
            fail(e);
        }
    }

    @Override
    public HudState.Skills read(Player player) {
        try {
            return skills.read(player);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return HudState.Skills.EMPTY_ROW;
        }
    }

    @Override
    public float cooldown(HudState.Skills state, int slot, float partialTick) {
        try {
            return skills.cooldown(state, slot, partialTick);
        } catch (RuntimeException | LinkageError e) {
            fail(e);
            return 0f;
        }
    }

    private void fail(Throwable error) {
        skills = SkillSource.EMPTY_ROW;
        Constants.LOG.warn("Hudscope: reading Spell Engine failed, the skill row stays empty until the game is restarted", error);
    }
}
