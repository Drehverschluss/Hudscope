package com.drehverschluss.hudscope.compat.spellengine;

import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.spell_engine.api.item.set.EquipmentSet;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.client.SpellEngineClient;
import net.spell_engine.client.gui.HudMessages;
import net.spell_engine.client.input.Keybindings;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.casting.SpellCaster;
import net.spell_engine.internals.container.SpellContainerSource;
import net.spell_engine.internals.cost.SpellCooldownManager;

/**
 * Reads the spell hotbar, the cast, the messages and the target of Spell Engine (tested with 1.10.9) from the local player.
 * This class and {@link SpellEngineHold} are the only ones with Spell Engine types; used through {@link SpellEngineSource}, which catches everything it throws.
 */
final class SpellEngineSkills implements SkillSource {
    private static final TagKey<Item> SPELL_BOOKS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_books"));

    /** A slot without the values that change every tick. */
    private record Entry(Holder<Spell> spell, ResourceLocation id, ResourceLocation icon, String key, Origin origin) {}

    private List<Entry> entries = List.of();
    private List<SpellHotbar.Slot> seenSlots;
    private ClientPacketListener connection;

    @Override
    public String mod() {
        return SpellEngineSource.MOD_ID;
    }

    @Override
    public Spells read(Player camera) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return Spells.EMPTY_ROW;
        }
        updateEntries(mc, player);
        boolean bypassed = bypassed(mc);
        SpellCooldownManager cooldowns = ((SpellCaster.Player) player).getCooldownManager();
        List<HudState.Skills.Slot> slots = new ArrayList<>(entries.size());
        for (Entry e : entries) {
            slots.add(new HudState.Skills.Slot(mod(), e.id, e.icon, e.key, e.origin, cooldown(cooldowns, e.spell, 0f), cooldowns.getCooldownDuration(e.spell),
                    0, false, false, bypassed));
        }
        return new Spells(true, slots, cast(player), message(), target(player));
    }

    @Override
    public HeldSpell press(ResourceLocation spell, KeyMapping key) {
        return new SpellEngineHold(spell, key);
    }

    @Override
    public boolean casting() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && ((SpellCaster.Client) player).getCastController().predictedProcess() != null;
    }

    @Override
    public boolean bypassed() {
        return bypassed(Minecraft.getInstance());
    }

    /** Same condition as in {@code SpellHotbar.handleSlotsInternal}. */
    static boolean bypassed(Minecraft mc) {
        return Keybindings.bypass_spell_hotbar.isDown() || SpellEngineClient.config.sneakingByPassSpellHotbar && mc.options.keyShift.isDown();
    }

    @Override
    public float cooldown(ResourceLocation spell, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            for (Entry e : entries) {
                if (e.id.equals(spell)) {
                    return cooldown(((SpellCaster.Player) player).getCooldownManager(), e.spell, partialTick);
                }
            }
        }
        return 0f;
    }

    /** Remaining share 0-1. A cooldown of 0 ticks divides by zero in Spell Engine (NaN). */
    private static float cooldown(SpellCooldownManager cooldowns, Holder<Spell> spell, float partialTick) {
        float progress = cooldowns.getCooldownProgress(spell, partialTick);
        return Float.isNaN(progress) ? 0f : progress;
    }

    /**
     * Spell Engine makes a new slot list every tick, but not while a screen is open. The old list is not read again then:
     * otherwise its spells would lose their origin as soon as the weapon or book is moved in the inventory. The list also
     * survives leaving a world, so after joining another one it counts only when it is new.
     */
    private void updateEntries(Minecraft mc, LocalPlayer player) {
        List<SpellHotbar.Slot> slots = SpellHotbar.INSTANCE.slots;
        if (player.connection != connection) {
            connection = player.connection;
            seenSlots = slots;
            entries = List.of();
        }
        if (slots == seenSlots) {
            return;
        }
        seenSlots = slots;
        List<Entry> next = new ArrayList<>(slots.size());
        for (SpellHotbar.Slot slot : slots) {
            Holder<Spell> spell = slot.spell();
            // the entry for using the held item (bow, shield) is no skill
            if (spell == null || slot.castMode() == SpellCast.Mode.ITEM_USE) {
                continue;
            }
            ResourceLocation id = spell.unwrapKey().map(ResourceKey::location).orElse(null);
            if (id != null) {
                next.add(new Entry(spell, id, SpellRender.iconTexture(id), KeyLabels.of(slot.getKeyBinding(mc.options)), origin(player, id)));
            }
        }
        entries = List.copyOf(next);
    }

    /** By the first container that holds the spell. Spell Engine lists a set bonus under the name of its set. */
    private static Origin origin(LocalPlayer player, ResourceLocation spell) {
        SpellContainerSource.SourcedContainer source = SpellContainerSource.getFirstSourceOfSpell(spell, player);
        if (source == null || source.name() == null) {
            return Origin.UNKNOWN;
        }
        return switch (source.name()) {
            case "main_hand" -> Origin.WEAPON;
            case "off_hand" -> isSpellBook(source) ? Origin.CLASS : Origin.WEAPON;
            case "curios" -> isSpellBook(source) ? Origin.CLASS : Origin.RELIC;
            case "armor", "equipment_set" -> Origin.ARMOR;
            default -> isActiveSet(player, source.name()) ? Origin.ARMOR : Origin.UNKNOWN;
        };
    }

    private static boolean isSpellBook(SpellContainerSource.SourcedContainer source) {
        return source.itemStack() != null && source.itemStack().is(SPELL_BOOKS);
    }

    private static boolean isActiveSet(LocalPlayer player, String name) {
        List<EquipmentSet.Result> sets = ((EquipmentSet.Owner) player).getActiveEquipmentSets();
        return sets != null && sets.stream().anyMatch(set -> name.equals(set.set().value().name()));
    }

    private static HudState.Cast cast(LocalPlayer player) {
        SpellCast.Progress progress = ((SpellCaster.Client) player).getSpellCastProgress();
        if (progress == null) {
            return null;
        }
        SpellCast.Process process = progress.process();
        Spell spell = process.spell().value();
        int color = spell.school != null ? spell.school.color : 0xFFFFFF;
        return new HudState.Cast(process.id(), progress.ratio(), process.length(), color, SpellParameters.isChanneled(spell));
    }

    private static HudState.Message message() {
        HudMessages.MessageState state = HudMessages.INSTANCE.currentError();
        return state != null && state.message != null && state.durationLeft > 0
                ? new HudState.Message(state.message, state.durationLeft, state.fadeOut) : null;
    }

    /** Like Spell Engine: only if its HUD config shows the target (off by default) and the spell being cast has exactly one. */
    private static String target(LocalPlayer player) {
        if (!SpellEngineClient.hudConfig.value.castbar.target.visible) {
            return "";
        }
        List<Entity> targets = ((SpellCaster.Client) player).getCurrentTargets();
        return targets.size() == 1 ? targets.getFirst().getName().getString() : "";
    }
}
