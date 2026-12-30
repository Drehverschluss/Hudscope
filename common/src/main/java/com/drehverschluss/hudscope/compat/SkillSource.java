package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.state.HudState;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The spells of one spell mod (Spell Engine, Iron's Spells). {@link SkillBar} puts the spells of all sources into the skill row.
 */
public interface SkillSource {
    /** Id of the spell mod. */
    String mod();

    /** Values for this tick; must not throw. */
    Spells read(Player player);

    /** Remaining cooldown of a spell of the current tick for this frame, 0-1; must not throw. */
    float cooldown(ResourceLocation spell, float partialTick);

    /** The belt has the skill row as soon as this mod is installed, also without a player. */
    default boolean alwaysRow() {
        return false;
    }

    /**
     * The player pressed a key of Hudscope for a spell; {@code key} is that key. The spell starts with the first {@link HeldSpell#tick()}, which
     * comes right after this. Must not throw.
     *
     * @return null: the spell is not there
     */
    default HeldSpell press(ResourceLocation spell, KeyMapping key) {
        return null;
    }

    /** A spell of this mod is being cast or channelled right now; must not throw. */
    default boolean casting() {
        return false;
    }

    /** The key with which the mod gives its keys back to the hotbar is held; must not throw. */
    default boolean bypassed() {
        return false;
    }

    /** The keys of this mod do nothing while a key of Hudscope on the same key casts something. */
    default boolean givesWay() {
        return false;
    }

    /** Start of every client tick with a player, before the keys are looked at; must not throw. */
    default void tickKeys() {}

    /**
     * What a spell mod has to show at this tick.
     *
     * @param row     the belt has the skill row, also without a spell
     * @param slots   the spells the player has right now, in the order of the mod; {@code casting} is set by {@link SkillBar}
     * @param cast    the spell being cast or channelled, null if none
     * @param message current message of the mod (cooldown, missing mana ...), null if none
     * @param target  name of the target of the spell being cast, empty if it is not to be shown
     */
    record Spells(boolean row, List<HudState.Skills.Slot> slots, HudState.Cast cast, HudState.Message message, String target) {
        public static final Spells NONE = new Spells(false, List.of(), null, null, "");
        /** The mod is there, but its spells cannot be read: free slots. */
        public static final Spells EMPTY_ROW = new Spells(true, List.of(), null, null, "");
    }
}
