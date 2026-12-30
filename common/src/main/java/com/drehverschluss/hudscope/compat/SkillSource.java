package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.state.HudState;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The spells of one spell mod (Spell Engine, Iron's Spells). {@link SkillBar} puts the spells of all sources into the skill row.
 */
public interface SkillSource {
    /** Id of the spell mod. */
    String mod();

    /** Name of the mod for the skill book. */
    String title();

    /** Id of an item, or a texture (16 x 16, full path): the sign on the bookmark of the mod in the skill book. Without it the icon of the first spell. */
    ResourceLocation symbol();

    /** Name of a spell the player has right now; must not throw. */
    default Component name(ResourceLocation spell) {
        return Component.literal(spell.toString());
    }

    /** What the mod says about a spell the player has right now, with his equipment; must not throw. Only for the skill book, not for every tick. */
    default SpellInfo info(ResourceLocation spell) {
        return SpellInfo.NONE;
    }

    /** A continuous spell that either runs while the key is held or from one press to the next ({@code pressOnce} in the skills config); must not throw. */
    default boolean canPressOnce(ResourceLocation spell) {
        return false;
    }

    /** Another number whenever the mod reads its spells again, for example because of other equipment. */
    default int revision() {
        return 0;
    }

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
