package com.drehverschluss.hudscope.compat.irons;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.compat.SpellInfo;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.CooldownInstance;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import io.redspace.ironsspellbooks.player.KeyMappings;
import io.redspace.ironsspellbooks.util.TooltipsUtils;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3f;

/**
 * Reads the spells, cooldowns, recasts and the cast of the local player from Iron's Spells (tested with 3.16.4); used through
 * {@link IronsSource}, which catches everything it throws. The number of a spell changes with the equipment, so it is only valid together with
 * the list it comes from; outside of this class a spell is known by its id.
 */
final class IronsSpells implements SkillSource {
    private static final int WHITE = 0xFFFFFF;

    /** A spell without the values that change every tick. {@code number}: its place in Iron's list, for the quick cast keys. */
    private record Entry(String name, ResourceLocation id, ResourceLocation icon, Origin origin, int number, SpellData data, CastSource source) {}

    private List<Entry> entries = List.of();
    private SpellSelectionManager seen;
    private ClientPacketListener connection;
    private boolean row;

    private final IronsCasts casts = new IronsCasts();
    private String castName = "";
    private int castColor = WHITE;

    /** Spells that threw an exception: not asked again. By identity, because their {@code hashCode} may be what fails. */
    private final Set<AbstractSpell> broken = Collections.newSetFromMap(new IdentityHashMap<>());

    @Override
    public String mod() {
        return IronsSource.MOD_ID;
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
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return Spells.NONE;
        }
        if (player.connection != connection) {
            connection = player.connection;
            row = false;
        }
        SpellSelectionManager manager = ClientMagicData.getSpellSelectionManager();
        // Iron's makes a new one whenever the equipment changes
        if (manager != seen) {
            seen = manager;
            entries = manager != null ? entries(manager) : List.of();
        }
        // once there was a spell the row stays until the player leaves the world, so the belt does not jump when the weapon changes
        row |= !entries.isEmpty();
        List<HudState.Skills.Slot> slots = new ArrayList<>(entries.size());
        int selected = manager != null ? manager.getGlobalSelectionIndex() : -1;
        for (Entry e : entries) {
            CooldownInstance cooldown = cooldown(e);
            boolean isSelected = e.number == selected;
            slots.add(new HudState.Skills.Slot(mod(), e.id, e.icon, key(e.number, isSelected), e.origin, share(cooldown, 0f),
                    cooldown != null ? Math.max(0, cooldown.getCooldownRemaining()) : 0, ClientMagicData.getRecasts().getRemainingRecastsForSpell(e.name),
                    isSelected, false, false));
        }
        return new Spells(row, slots, cast(), null, "");
    }

    @Override
    public float cooldown(ResourceLocation spell, float partialTick) {
        for (Entry e : entries) {
            if (e.id.equals(spell)) {
                return share(cooldown(e), partialTick);
            }
        }
        return 0f;
    }

    private static CooldownInstance cooldown(Entry e) {
        return ClientMagicData.getCooldowns().getSpellCooldowns().get(e.name);
    }

    private static float share(CooldownInstance cooldown, float partialTick) {
        if (cooldown == null || cooldown.getSpellCooldown() <= 0) {
            return 0f;
        }
        return Mth.clamp((cooldown.getCooldownRemaining() - partialTick) / cooldown.getSpellCooldown(), 0f, 1f);
    }

    /** The quick cast key of the spell. Without one, the selected spell has the key that casts the selected spell. */
    private static String key(int number, boolean selected) {
        String quick = number < KeyMappings.QUICK_CAST_MAPPINGS.size() ? KeyLabels.of(KeyMappings.QUICK_CAST_MAPPINGS.get(number)) : "";
        return quick.isEmpty() && selected ? KeyLabels.of(KeyMappings.SPELLBOOK_CAST_ACTIVE_KEYMAP) : quick;
    }

    @Override
    public boolean canPressOnce(ResourceLocation id) {
        Entry e = entry(id);
        return e != null && e.data.getSpell().getCastType() == CastType.CONTINUOUS;
    }

    @Override
    public int revision() {
        return System.identityHashCode(seen);
    }

    private Entry entry(ResourceLocation spell) {
        for (Entry e : entries) {
            if (e.id.equals(spell)) {
                return e;
            }
        }
        return null;
    }

    @Override
    public Component name(ResourceLocation id) {
        Entry e = entry(id);
        return e != null ? e.data.getSpell().getDisplayName(Minecraft.getInstance().player) : SkillSource.super.name(id);
    }

    /** The lines Iron's shows for a spell in an item, with the same methods. */
    @Override
    public SpellInfo info(ResourceLocation id) {
        Entry e = entry(id);
        LocalPlayer player = Minecraft.getInstance().player;
        if (e == null || player == null) {
            return SpellInfo.NONE;
        }
        AbstractSpell spell = e.data.getSpell();
        int level = spell.getLevelFor(e.data.getLevel(), player);
        List<? extends Component> tooltip = SpellInfo.ask(id, "the tooltip", () -> TooltipsUtils.formatActiveSpellTooltip(ItemStack.EMPTY, e.data, e.source, player)
                .stream().filter(line -> !line.getString().isBlank()).toList(), List.of());
        return new SpellInfo.Builder(id)
                .values("the damage and the other effects", () -> spell.getUniqueInfo(level, player).stream()
                        .map(line -> line.withStyle(line.getStyle().applyTo(TooltipsUtils.getStyleFor(player, spell)))).toList())
                .value("the level", () -> Component.translatable("tooltip.irons_spellbooks.level", TooltipsUtils.getLevelComponenet(e.data, player)))
                .value("the mana cost", () -> {
                    Component cost = TooltipsUtils.getManaCostComponent(spell.getCastType(), spell.getManaCost(level));
                    // the server can make the spells of weapons free, the tooltip knows that
                    return tooltip.stream().anyMatch(line -> line.getString().equals(cost.getString())) ? cost : null;
                })
                .value("the cooldown", () -> {
                    int cooldown = MagicManager.getEffectiveSpellCooldown(spell, player, e.source);
                    return cooldown > 0 ? Component.translatable("tooltip.irons_spellbooks.cooldown_length_seconds", Utils.timeFromTicks(cooldown, 2)) : null;
                })
                .value("the cast time", () -> TooltipsUtils.getCastTimeComponent(spell.getCastType(), Utils.timeFromTicks(spell.getEffectiveCastTime(level, player), 2)))
                .text("the tooltip", () -> tooltip)
                .text("the description", () -> spell.obfuscateStats(player) ? List.of()
                        : List.of(Component.translatable(spell.getComponentId() + ".guide").withStyle(ChatFormatting.GRAY)))
                .build();
    }

    @Override
    public HeldSpell press(ResourceLocation spell, KeyMapping key) {
        return casts.press(spell);
    }

    @Override
    public boolean casting() {
        return casts.casting();
    }

    @Override
    public void tickKeys() {
        casts.tick();
    }

    private List<Entry> entries(SpellSelectionManager manager) {
        List<SpellSelectionManager.SelectionOption> options = manager.getAllSpells();
        List<Entry> next = new ArrayList<>(options.size());
        for (int i = 0; i < options.size(); i++) {
            SpellSelectionManager.SelectionOption option = options.get(i);
            AbstractSpell spell = option.spellData.getSpell();
            // spells of an addon that is gone
            if (spell == SpellRegistry.none() || broken.contains(spell)) {
                continue;
            }
            try {
                next.add(new Entry(spell.getSpellId(), Objects.requireNonNull(spell.getSpellResource()), spell.getSpellIconResource(), origin(option.slot), i,
                        option.spellData, option.getCastSource()));
            } catch (RuntimeException | LinkageError e) {
                skip(spell, e);
            }
        }
        return next;
    }

    /** By the slot of the item: the book, both hands, the armor, else a slot of Curios like "ring_0". */
    private static Origin origin(String slot) {
        return switch (slot) {
            case "spellbook" -> Origin.CLASS;
            case "mainhand", "offhand" -> Origin.WEAPON;
            case "head", "chest", "legs", "feet" -> Origin.ARMOR;
            default -> slot.matches(".+_\\d+") ? Origin.RELIC : Origin.UNKNOWN;
        };
    }

    private HudState.Cast cast() {
        CastType type = ClientMagicData.getCastType();
        if (!ClientMagicData.isCasting() || type != CastType.LONG && type != CastType.CONTINUOUS) {
            return null;
        }
        String name = ClientMagicData.getCastingSpellId();
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null) {
            return null;
        }
        if (!name.equals(castName)) {
            castName = name;
            castColor = color(SpellRegistry.getSpell(name));
        }
        return new HudState.Cast(id, ClientMagicData.getCastCompletionPercent(), ClientMagicData.getCastDuration(), castColor, type == CastType.CONTINUOUS);
    }

    /** Colour of the school, white if the spell does not tell it. */
    private int color(AbstractSpell spell) {
        if (broken.contains(spell)) {
            return WHITE;
        }
        try {
            Vector3f color = spell.getSchoolType().getTargetingColor();
            return channel(color.x()) << 16 | channel(color.y()) << 8 | channel(color.z());
        } catch (RuntimeException | LinkageError e) {
            skip(spell, e);
            return WHITE;
        }
    }

    private static int channel(float value) {
        return Mth.clamp(Math.round(value * 255f), 0, 255);
    }

    /** An addon spell that fails must not switch off the spells of all others. */
    private void skip(AbstractSpell spell, Throwable error) {
        if (broken.add(spell)) {
            Constants.LOG.warn("Hudscope: a spell of an Iron's Spells addon ({}) cannot be read and is left out", spell.getClass().getName(), error);
        }
    }
}
