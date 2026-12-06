package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/**
 * Where the skill row gets its slots (Spell Engine from phase 5). Without Spell Engine the belt has no skill row.
 */
public interface SkillSource {
    /** No Spell Engine: no skill row, flat belt. */
    SkillSource NONE = player -> HudState.Skills.ABSENT;

    /** Spell Engine is installed, but its slots are not read yet (phase 2): nine empty frames. */
    SkillSource EMPTY_ROW = player -> HudState.Skills.EMPTY_ROW;

    /** Values for this tick; must not throw. */
    HudState.Skills read(Player player);
}
