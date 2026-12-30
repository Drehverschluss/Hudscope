package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.compat.controls.ControlSource;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.input.SkillKeys;
import com.drehverschluss.hudscope.skill.BarOrder;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.HudState.Skills.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/**
 * The skill row of the belt and the skill bars 2 and 3: the spells of all {@link SkillSource}s and the functions of the controls screen
 * ({@link ControlSource}) in their slots ({@link SkillAssignment}, the places are in {@link SkillsConfig}). Without places the sources follow
 * each other in their order and fill one bar after the other, also the ones that are not shown.
 * <p>
 * While the keys are shared the bars can change places ({@link BarOrder}). "Place" is where a bar is shown: 0 is the belt, 1 and 2 are the
 * skill bars 2 and 3; without that every bar is at its own place.
 */
public final class SkillBar {
    /** No spell mod: no skill row, flat belt. */
    public static final SkillBar NONE = new SkillBar(List.of());

    private final List<SkillSource> sources;
    private final ControlSource controls = new ControlSource();
    private final Begun[] casts;
    private int begun;

    private List<SpellKey> seenSpells = List.of();
    /** The same with their values, in the same order. */
    private List<Slot> spells = List.of();
    private Map<SpellKey, Place> seenPlaces;
    /** For every slot of every bar the number of its spell in {@link #seenSpells}, or {@link SkillAssignment#FREE}. */
    private int[] assigned = noSlots();

    private final BarOrder order = new BarOrder();
    private int arrangement;
    private ClientPacketListener connection;
    private SpellKey selected;

    /** The cast of a source at the last tick and the number of its start; the highest number started last. */
    private record Begun(HudState.Cast cast, int number) {}

    public SkillBar(List<SkillSource> sources) {
        this.sources = List.copyOf(sources);
        casts = new Begun[sources.size()];
    }

    private static int[] noSlots() {
        int[] slots = new int[SkillAssignment.BARS * SkillAssignment.SLOTS];
        Arrays.fill(slots, SkillAssignment.FREE);
        return slots;
    }

    /** There is no spell mod. */
    public boolean isEmpty() {
        return sources.isEmpty();
    }

    /** The belt has the skill row before anything is read. */
    public boolean alwaysRow() {
        return sources.stream().anyMatch(SkillSource::alwaysRow);
    }

    /** Values for this tick. */
    public HudState.Skills read(Player player) {
        boolean book = HudscopeConfig.skillBook();
        List<Slot> functions = book ? controls.read() : List.of();
        if (sources.isEmpty() && functions.isEmpty()) {
            spells = List.of();
            seenSpells = List.of();
            seenPlaces = null;
            assigned = noSlots();
            return HudState.Skills.ABSENT;
        }
        boolean row = !functions.isEmpty();
        List<Slot> all = new ArrayList<>();
        HudState.Message message = null;
        Begun shown = null;
        String target = "";
        for (int i = 0; i < casts.length; i++) {
            SkillSource.Spells read = sources.get(i).read(player);
            row |= read.row();
            for (Slot slot : read.slots()) {
                all.add(read.cast() != null && read.cast().spell().equals(slot.spell()) ? slot.cast() : slot);
            }
            if (message == null) {
                message = read.message();
            }
            casts[i] = follow(casts[i], read.cast());
            if (casts[i] != null && (shown == null || casts[i].number > shown.number)) {
                shown = casts[i];
                target = read.target();
            } else if (shown == null && target.isEmpty()) {
                target = read.target();
            }
        }
        all.addAll(functions);
        spells = List.copyOf(all);
        arrange(spells, book);
        return new HudState.Skills(row, bars(spells, book), shown != null ? shown.cast : null, message, target);
    }

    /** A cast that was not there at the last tick, is of another spell or starts again gets a new number. */
    private Begun follow(Begun before, HudState.Cast cast) {
        if (cast == null) {
            return null;
        }
        boolean same = before != null && before.cast.spell().equals(cast.spell()) && before.cast.ratio() <= cast.ratio();
        return new Begun(cast, same ? before.number : ++begun);
    }

    // ------------------------------------------------------------------------------------------------ which spell is where

    /** Puts the spells into their slots and the bars to their places. */
    private void arrange(List<Slot> spells, boolean book) {
        List<SpellKey> keys = new ArrayList<>(spells.size());
        SpellKey nowSelected = null;
        for (Slot slot : spells) {
            SpellKey key = new SpellKey(slot.mod(), slot.spell());
            keys.add(key);
            if (slot.selected()) {
                nowSelected = key;
            }
        }
        Map<SpellKey, Place> places = book ? SkillsConfig.places() : Map.of();
        boolean sameSpells = keys.equals(seenSpells);
        if (places != seenPlaces || !sameSpells) {
            seenPlaces = places;
            seenSpells = keys;
            assigned = SkillAssignment.assign(keys, places, SpellKey::isControl);
        }
        ClientPacketListener now = Minecraft.getInstance().getConnection();
        if (now != connection || !book || !HudscopeConfig.sharedKeys()) {
            connection = now;
            if (order.at(0) != 0 || order.at(1) != 1) {
                order.reset();
                arrangement++;
            }
        } else {
            boolean moved = order.settle(filled());
            // the player selected another spell with the wheel of the spell mod; a change of the equipment also changes the selection
            if (sameSpells && nowSelected != null && selected != null && !nowSelected.equals(selected)) {
                int bar = barOf(nowSelected);
                moved |= bar >= 0 && order.bring(bar);
            }
            if (moved) {
                arrangement++;
            }
        }
        selected = nowSelected;
    }

    /** The bars that have something in them. */
    private boolean[] filled() {
        boolean[] filled = new boolean[SkillAssignment.BARS];
        for (int i = 0; i < assigned.length; i++) {
            filled[i / SkillAssignment.SLOTS] |= assigned[i] != SkillAssignment.FREE;
        }
        return filled;
    }

    /** The bar a spell is in, from 0; -1: in none. */
    private int barOf(SpellKey spell) {
        for (int i = 0; i < assigned.length; i++) {
            if (assigned[i] != SkillAssignment.FREE && seenSpells.get(assigned[i]).equals(spell)) {
                return i / SkillAssignment.SLOTS;
            }
        }
        return -1;
    }

    /** The slots at every place up to the last filled one, the belt first. */
    private List<List<Slot>> bars(List<Slot> spells, boolean book) {
        boolean toHotbar = book && bypassed();
        Set<String> taken = book ? takenKeys() : Set.of();
        List<List<Slot>> bars = new ArrayList<>(SkillAssignment.BARS);
        for (int place = 0; place < SkillAssignment.BARS; place++) {
            int first = order.at(place) * SkillAssignment.SLOTS;
            int size = SkillAssignment.SLOTS;
            while (size > 0 && assigned[first + size - 1] == SkillAssignment.FREE) {
                size--;
            }
            List<Slot> bar = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                int number = assigned[first + i];
                bar.add(number == SkillAssignment.FREE ? Slot.FREE : book ? keyed(spells.get(number), place, i, seenSpells.get(number), toHotbar, taken) : spells.get(number));
            }
            bars.add(List.copyOf(bar));
        }
        return List.copyOf(bars);
    }

    /** The labels of the keys of Hudscope that cast something right now. */
    private Set<String> takenKeys() {
        Set<String> taken = new HashSet<>();
        for (int place = 0; place < SkillAssignment.BARS; place++) {
            for (int i = 0; i < SkillAssignment.SLOTS; i++) {
                SpellKey spell = spellAt(place, i);
                KeyMapping key = spell != null ? SkillKeys.keyAt(place, i, spell) : null;
                if (key != null) {
                    taken.add(KeyLabels.of(key));
                }
            }
        }
        return taken;
    }

    /** With the key of Hudscope if there is one, else with the one its mod shows, unless that one belongs to another slot now. */
    private Slot keyed(Slot slot, int place, int i, SpellKey spell, boolean toHotbar, Set<String> taken) {
        KeyMapping key = SkillKeys.keyAt(place, i, spell);
        if (key == null) {
            SkillSource source = taken.contains(slot.key()) ? source(slot.mod()) : null;
            return source != null && source.givesWay() ? slot.withKey("", slot.bypassed()) : slot;
        }
        return slot.withKey(KeyLabels.of(key), toHotbar && SkillKeys.hotbarKey(key) != null);
    }

    /** Remaining cooldown of a slot of the current tick for this frame, 0-1. */
    public float cooldown(Slot slot, float partialTick) {
        SkillSource source = source(slot.mod());
        return source != null ? source.cooldown(slot.spell(), partialTick) : slot.cooldown();
    }

    private SkillSource source(String mod) {
        for (SkillSource source : sources) {
            if (source.mod().equals(mod)) {
                return source;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ skill book

    /** Everything the player has right now: the spells in the order of their mods, then the functions of the controls screen that have a slot now. */
    public List<Slot> spells() {
        List<Slot> all = new ArrayList<>(spells.stream().filter(slot -> !slot.mod().equals(SpellKey.CONTROLS)).toList());
        all.addAll(controls.read());
        return all;
    }

    /** A continuous spell of a mod that lets the player choose whether to hold the key or to press it once. */
    public boolean canPressOnce(SpellKey spell) {
        SkillSource source = source(spell.mod());
        return source != null && source.canPressOnce(spell.spell());
    }

    public List<SkillSource> sources() {
        return sources;
    }

    /** Where a bar is shown, both from 0: 0 is the belt. */
    public int placeOf(int bar) {
        for (int place = 0; place < SkillAssignment.BARS; place++) {
            if (order.at(place) == bar) {
                return place;
            }
        }
        return bar;
    }

    /** Name of a spell or function. */
    public Component name(SpellKey spell) {
        SkillSource source = source(spell.mod());
        Component name = spell.isControl() ? ControlSource.name(spell) : source != null ? source.name(spell.spell()) : null;
        return name != null ? name : Component.literal(spell.isControl() ? spell.controlName() : spell.spell().toString());
    }

    /** What its mod says about a spell. */
    public SpellInfo info(SpellKey spell) {
        SkillSource source = source(spell.mod());
        return source != null ? source.info(spell.spell()) : SpellInfo.NONE;
    }

    // ------------------------------------------------------------------------------------------------ keys

    /** The key for the next bar: the next one with something in it comes into the belt. @return false: there is no other one */
    public boolean nextBar() {
        boolean changed = order.next(filled());
        if (changed) {
            arrangement++;
        }
        return changed;
    }

    /** Another number whenever bars changed places. */
    public int arrangement() {
        return arrangement;
    }

    /** What is in a slot of a place, both from 0; null: nothing. */
    public SpellKey spellAt(int place, int slot) {
        int number = assigned[order.at(place) * SkillAssignment.SLOTS + slot];
        return number == SkillAssignment.FREE ? null : seenSpells.get(number);
    }

    /** The player has this spell right now, with or without a slot. */
    public boolean has(SpellKey spell) {
        return seenSpells.contains(spell);
    }

    /** The spell the player selected in the spell mod (Iron's Spells); null: none. */
    public SpellKey selected() {
        return selected;
    }

    /** Starts a spell or a function with a key of Hudscope; null: it is not there. */
    public HeldSpell press(SpellKey spell, KeyMapping key) {
        if (spell.isControl()) {
            return controls.press(spell);
        }
        SkillSource source = source(spell.mod());
        return source != null ? source.press(spell.spell(), key) : null;
    }

    /** A spell of another spell mod is being cast. */
    public boolean otherModCasts(String mod) {
        return sources.stream().anyMatch(source -> !source.mod().equals(mod) && source.casting());
    }

    /** The keys that are also the ones of the hotbar go to the hotbar right now. */
    public boolean bypassed() {
        return sources.stream().anyMatch(SkillSource::bypassed);
    }

    public void tickKeys() {
        sources.forEach(SkillSource::tickKeys);
    }
}
