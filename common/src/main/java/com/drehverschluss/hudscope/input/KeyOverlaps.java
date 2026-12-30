package com.drehverschluss.hudscope.input;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.skill.SpellKey;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * What else a key of Hudscope does: the other functions in the controls of the game, with their category, and the spells that have the same
 * key themselves. Keys that only work in a screen do not count, and the keys of the bars 2 and 3 only while every bar has its own.
 *
 * @param same functions on the same key with the same modifier: one press does all of them
 * @param held functions on the modifier alone, for example sneaking for Shift+1: they run while the modifier is held
 * @param hotbar slots of the hotbar on the same key: they do not get the key while it casts something ({@link SkillKeys}), so this is no conflict
 */
public record KeyOverlaps(List<Component> same, List<Component> held, List<Component> hotbar) {
    public static final KeyOverlaps NONE = new KeyOverlaps(List.of(), List.of(), List.of());

    /** How the keys of two mappings go together. */
    public enum Kind { NONE, SAME, MODIFIER }

    /** @param spells the spells the player has right now, only their keys do something */
    public static KeyOverlaps of(KeyMapping key, Collection<SpellKey> spells) {
        if (key == null || key.isUnbound()) {
            return NONE;
        }
        List<Component> same = new ArrayList<>();
        List<Component> held = new ArrayList<>();
        List<Component> hotbar = new ArrayList<>();
        // the key for the next bar does not take it from the hotbar
        List<KeyMapping> gives = key == SkillKeys.NEXT_BAR ? List.of() : List.of(Minecraft.getInstance().options.keyHotbarSlots);
        for (KeyMapping other : Minecraft.getInstance().options.keyMappings) {
            Kind kind = other == key ? Kind.NONE : ClientServices.HUD.overlap(key, other);
            if (kind != Kind.NONE && SkillKeys.works(other)) {
                (kind == Kind.MODIFIER ? held : gives.contains(other) ? hotbar : same).add(Component.translatable(other.getName()).append(" (").append(Component.translatable(other.getCategory())).append(")"));
            }
        }
        for (SpellKey spell : spells) {
            KeyMapping other = SkillKeys.spellKey(spell);
            Kind kind = other == null || other == key ? Kind.NONE : ClientServices.HUD.overlap(key, other);
            if (kind != Kind.NONE) {
                (kind == Kind.SAME ? same : held).add(HudSources.skills().name(spell));
            }
        }
        return same.isEmpty() && held.isEmpty() && hotbar.isEmpty() ? NONE : new KeyOverlaps(List.copyOf(same), List.copyOf(held), List.copyOf(hotbar));
    }

    /** "Open backpack (Sophisticated Backpacks), Roll (Combat Roll)". */
    public static Component join(List<Component> names) {
        var all = Component.empty();
        for (int i = 0; i < names.size(); i++) {
            all.append(i == 0 ? "" : ", ").append(names.get(i));
        }
        return all;
    }

    /** The nine keys of a bar act right now: the ones of bar 1 always, the others while every bar has its own. */
    static boolean acts(int bar) {
        return bar == 0 || !HudscopeConfig.sharedKeys();
    }
}
