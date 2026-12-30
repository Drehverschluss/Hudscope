package com.drehverschluss.hudscope.compat.irons;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.compat.SpellInfo;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Entry to the integration of Iron's Spells 'n Spellbooks (spells, casts and mana), without any class of Iron's itself. Spells and mana have
 * a connection each: if one of them fails, the other one still works.
 */
public final class IronsSource implements SkillSource {
    public static final String MOD_ID = "irons_spellbooks";
    private static final String NAME = "Iron's Spells 'n Spellbooks";

    private static final ResourceLocation SYMBOL = ResourceLocation.fromNamespaceAndPath(MOD_ID, "iron_spell_book");

    private final ModLink spellLink = new ModLink(NAME, "its spells are not in the belt, Iron's Spells shows its own spell bar and cast bar");
    private final ModLink manaLink = new ModLink(NAME, "its mana is not in the right orb, Iron's Spells shows its own mana bar");
    private SkillSource spells;

    /** Only call this if Iron's Spells is installed. */
    public IronsSource() {
        spellLink.run(() -> spells = new IronsSpells());
    }

    /** The spells and casts can be read. */
    public boolean spellsWork() {
        return spellLink.works();
    }

    @Override
    public String mod() {
        return MOD_ID;
    }

    @Override
    public String title() {
        return "Iron's Spells";
    }

    @Override
    public ResourceLocation symbol() {
        return SYMBOL;
    }

    @Override
    public Component name(ResourceLocation spell) {
        return spellLink.works() ? SpellInfo.ask(spell, "the name", () -> spells.name(spell), SkillSource.super.name(spell)) : SkillSource.super.name(spell);
    }

    @Override
    public boolean canPressOnce(ResourceLocation spell) {
        return spellLink.works() && SpellInfo.ask(spell, "the cast type", () -> spells.canPressOnce(spell), false);
    }

    @Override
    public int revision() {
        return spellLink.get(spells::revision, 0);
    }

    @Override
    public SpellInfo info(ResourceLocation spell) {
        return spellLink.works() ? SpellInfo.ask(spell, "the values", () -> spells.info(spell), SpellInfo.NONE) : SpellInfo.NONE;
    }

    @Override
    public Spells read(Player player) {
        return spellLink.get(() -> spells.read(player), Spells.NONE);
    }

    @Override
    public HeldSpell press(ResourceLocation spell, KeyMapping key) {
        return spellLink.get(() -> HeldSpell.guarded(spellLink, spells.press(spell, key)), null);
    }

    @Override
    public boolean casting() {
        return spellLink.get(spells::casting, false);
    }

    @Override
    public void tickKeys() {
        spellLink.run(spells::tickKeys);
    }

    @Override
    public float cooldown(ResourceLocation spell, float partialTick) {
        return spellLink.get(() -> spells.cooldown(spell, partialTick), 0f);
    }

    /** Iron's own mana; with the Mana Bridge the shared one in the unit of Iron's Spells. */
    public HudState.Mana mana(Player player) {
        return manaLink.get(() -> IronsMana.read(player), HudState.Mana.ABSENT);
    }
}
