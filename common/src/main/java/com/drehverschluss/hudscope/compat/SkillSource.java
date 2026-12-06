package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.world.entity.player.Player;

/**
 * Where the skill row gets its slots (Spell Engine). Without Spell Engine the belt has no skill row.
 */
public interface SkillSource {
    /** No Spell Engine: no skill row, flat belt. */
    SkillSource NONE = player -> HudState.Skills.ABSENT;

    /** Spell Engine is installed, but its slots cannot be read: nine empty frames. */
    SkillSource EMPTY_ROW = player -> HudState.Skills.EMPTY_ROW;

    /** Values for this tick; must not throw. */
    HudState.Skills read(Player player);

    /**
     * Remaining cooldown of a slot for this frame, 0-1; must not throw.
     *
     * @param state what {@link #read} returned for the current tick
     */
    default float cooldown(HudState.Skills state, int slot, float partialTick) {
        return state.slots().get(slot).cooldown();
    }
}
