package com.drehverschluss.hudscope.compat.spellengine;

import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.compat.SpellInfo;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.item.set.EquipmentSet;
import net.spell_engine.api.spell.Spell;
import net.spell_engine.client.SpellEngineClient;
import net.spell_engine.client.gui.HudMessages;
import net.spell_engine.client.gui.SpellTooltip;
import net.spell_engine.client.input.Keybindings;
import net.spell_engine.client.input.SpellHotbar;
import net.spell_engine.client.util.SpellRender;
import net.spell_engine.internals.SpellParameters;
import net.spell_engine.internals.casting.SpellCast;
import net.spell_engine.internals.casting.SpellCaster;
import net.spell_engine.internals.container.SpellContainerSource;
import net.spell_engine.internals.cost.SpellCooldownManager;
import net.spell_engine.internals.impact.SpellEstimation;

/**
 * Reads the spell hotbar, the cast, the messages and the target of Spell Engine (tested with 1.10.9) from the local player.
 * This class and {@link SpellEngineHold} are the only ones with Spell Engine types; used through {@link SpellEngineSource}, which catches everything it throws.
 */
final class SpellEngineSkills implements SkillSource {
    private static final TagKey<Item> SPELL_BOOKS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("spell_engine", "spell_books"));

    /** A slot without the values that change every tick. */
    private record Entry(Holder<Spell> spell, ResourceLocation id, ResourceLocation icon, String key, Origin origin) {}

    private List<Entry> entries = List.of();
    /** Filled at the end of every tick, see {@link #updateEntries}. */
    private final SpellHotbar hotbar = new SpellHotbar();

    @Override
    public String mod() {
        return SpellEngineSource.MOD_ID;
    }

    @Override
    public String title() {
        return mod();
    }

    @Override
    public ResourceLocation symbol() {
        return null;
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
    public Component name(ResourceLocation spell) {
        return Component.translatable(SpellTooltip.spellTranslationKey(spell));
    }

    /**
     * The lines of Spell Engine's own tooltip with details. Its description has the damage in the middle of the text, so the damage and the
     * healing come from the estimation the tooltip uses as well.
     */
    @Override
    public SpellInfo info(ResourceLocation id) {
        LocalPlayer player = Minecraft.getInstance().player;
        Entry e = entries.stream().filter(entry -> entry.id.equals(id)).findFirst().orElse(null);
        if (e == null || player == null) {
            return SpellInfo.NONE;
        }
        Spell spell = e.spell.value();
        ItemStack held = player.getMainHandItem();
        TextColor description = TextColor.fromLegacyFormat(ChatFormatting.getByName((spell.tooltip != null ? spell.tooltip : Spell.Tooltip.DEFAULT).description.color));
        return new SpellInfo.Builder(id)
                .values("the damage", () -> estimated("hudscope.book.damage", SpellEstimation.estimate(spell, player, held).damage()))
                .values("the healing", () -> estimated("hudscope.book.healing", SpellEstimation.estimate(spell, player, held).heal()))
                .values("the details", () -> SpellTooltip.spellDescriptionWithDetails(id, player, held, 0).stream()
                        .filter(line -> description == null || !description.equals(line.getStyle().getColor())).toList())
                .text("the tooltip", () -> SpellTooltip.spellEntry(id, player, held, true, 0))
                .build();
    }

    private static List<Component> estimated(String key, List<SpellEstimation.EstimatedValue> values) {
        return values.stream().filter(value -> value.max() > 0)
                .<Component>map(value -> Component.translatable(key, SpellTooltip.formattedRange(value.min(), value.max()))).distinct().toList();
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
     * Spell Engine fills its own hotbar at the start of a tick and looks at the weapon, book and jewelry of the player after that. Read at the
     * end of the tick, its list still has the spells of the weapon that was put away, but their source is gone and their keys belong to the new
     * item. So a hotbar of our own is filled here in the same way: it has the spells and their sources from the same moment, also while a
     * screen is open. The one of Spell Engine is not touched, because the game reacts to its changes.
     */
    private void updateEntries(Minecraft mc, LocalPlayer player) {
        hotbar.update(player, mc.options);
        List<SpellHotbar.Slot> slots = hotbar.slots;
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
