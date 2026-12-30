package com.drehverschluss.hudscope.skill;

import net.minecraft.resources.ResourceLocation;

/**
 * A spell of one mod. An addon may register the same id in two spell mods, so the id alone is not enough.
 *
 * @param mod   id of the spell mod ("spell_engine", "irons_spellbooks"), not of the addon
 * @param spell id of the spell
 */
public record SpellKey(String mod, ResourceLocation spell) {
    @Override
    public String toString() {
        return spell + " (" + mod + ")";
    }
}
