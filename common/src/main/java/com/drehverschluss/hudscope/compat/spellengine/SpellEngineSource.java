package com.drehverschluss.hudscope.compat.spellengine;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.compat.SpellInfo;
import com.drehverschluss.hudscope.input.HeldSpell;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Entry to the Spell Engine integration, without any Spell Engine class itself. {@link SpellEngineSkills} reads internals of
 * Spell Engine that may change with any version. After an error the skill row stays empty and Spell Engine's own HUD is shown
 * again, so the player still sees the spells.
 */
public final class SpellEngineSource implements SkillSource {
    public static final String MOD_ID = "spell_engine";

    /** The mod itself only has books and scrolls, which look like the sign of Iron's Spells: a staff. */
    private static final ResourceLocation SYMBOL = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/skill_book/spell_engine.png");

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
    public String mod() {
        return MOD_ID;
    }

    @Override
    public String title() {
        return "Spell Engine";
    }

    @Override
    public ResourceLocation symbol() {
        return SYMBOL;
    }

    @Override
    public Component name(ResourceLocation spell) {
        return link.works() ? SpellInfo.ask(spell, "the name", () -> skills.name(spell), SkillSource.super.name(spell)) : SkillSource.super.name(spell);
    }

    @Override
    public SpellInfo info(ResourceLocation spell) {
        return link.works() ? SpellInfo.ask(spell, "the values", () -> skills.info(spell), SpellInfo.NONE) : SpellInfo.NONE;
    }

    @Override
    public boolean alwaysRow() {
        return true;
    }

    /** They are let go then ({@link SpellEngineHold}), and the ones of the hotbar by {@code SkillKeys}. */
    @Override
    public boolean givesWay() {
        return true;
    }

    @Override
    public Spells read(Player player) {
        return link.get(() -> skills.read(player), Spells.EMPTY_ROW);
    }

    @Override
    public HeldSpell press(ResourceLocation spell, KeyMapping key) {
        return link.get(() -> HeldSpell.guarded(link, skills.press(spell, key)), null);
    }

    @Override
    public boolean casting() {
        return link.get(skills::casting, false);
    }

    @Override
    public boolean bypassed() {
        return link.get(skills::bypassed, false);
    }

    @Override
    public float cooldown(ResourceLocation spell, float partialTick) {
        return link.get(() -> skills.cooldown(spell, partialTick), 0f);
    }
}
