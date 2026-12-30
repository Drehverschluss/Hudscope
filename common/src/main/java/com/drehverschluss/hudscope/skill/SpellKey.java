package com.drehverschluss.hudscope.skill;

import com.drehverschluss.hudscope.Constants;
import net.minecraft.resources.ResourceLocation;

/**
 * A spell of one mod. An addon may register the same id in two spell mods, so the id alone is not enough. Functions of the controls screen
 * ({@link #control}) are handled like the spells of a mod of their own.
 *
 * @param mod   id of the spell mod ("spell_engine", "irons_spellbooks"), not of the addon
 * @param spell id of the spell
 */
public record SpellKey(String mod, ResourceLocation spell) {
    /** Instead of a spell mod: the functions of the controls screen. */
    public static final String CONTROLS = "controls";
    private static final String PLAIN = "abcdefghijklmnopqrstuvwxyz0123456789._/";

    /** A function of the controls screen by the name of its key mapping ({@code key.inventory}); such a name may have any characters. */
    public static SpellKey control(String name) {
        StringBuilder path = new StringBuilder();
        for (char c : name.toCharArray()) {
            if (PLAIN.indexOf(c) >= 0) {
                path.append(c);
            } else {
                path.append('-').append(Integer.toHexString(c)).append('-');
            }
        }
        return new SpellKey(CONTROLS, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path.toString()));
    }

    public boolean isControl() {
        return mod.equals(CONTROLS);
    }

    /** The name {@link #control} was made from. */
    public String controlName() {
        StringBuilder name = new StringBuilder();
        String path = spell.getPath();
        for (int i = 0; i < path.length(); i++) {
            int end = path.charAt(i) == '-' ? path.indexOf('-', i + 1) : -1;
            if (end > 0) {
                name.append((char) Integer.parseInt(path.substring(i + 1, end), 16));
                i = end;
            } else {
                name.append(path.charAt(i));
            }
        }
        return name.toString();
    }

    @Override
    public String toString() {
        return isControl() ? controlName() + " (controls)" : spell + " (" + mod + ")";
    }
}
