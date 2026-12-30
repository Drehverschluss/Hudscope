package com.drehverschluss.hudscope.skill;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What the player changes in the skill book: every method makes new places from the ones before ({@link SkillAssignment} then says what is in
 * which slot). Slots are counted from 0 over all bars, bar 1 first.
 * <p>
 * The spells that fill the free slots by themselves keep the slots they have when something changes: they get them as their own places first,
 * else all of them would move up. These count as given before all others, so they never take a slot from a spell the player put there himself.
 * Spells he does not have right now keep their places in any case.
 * <p>
 * Plain Java without Minecraft classes, so it can be tested alone.
 */
public final class SkillPlaces {
    private SkillPlaces() {}

    /**
     * Puts a spell into a slot. What was there goes to the slot the spell comes from, else to the first free one ({@link #firstFree}).
     *
     * @param fixed what never fills a slot by itself (functions of the controls screen)
     * @param shown the bars the player sees, they are filled first
     */
    public static <K> Map<K, Place> put(List<K> spells, Map<K, Place> places, Predicate<K> fixed, K spell, int slot, boolean[] shown) {
        int[] before = SkillAssignment.assign(spells, places, fixed);
        Map<K, Place> next = settled(spells, places, before);
        K other = before[slot] == SkillAssignment.FREE ? null : spells.get(before[slot]);
        int from = slotOf(spells, before, spell);
        if (other != null && !other.equals(spell)) {
            String item = item(places, other);
            next.remove(other);
            int to = from >= 0 ? from : firstFree(before, shown);
            if (to >= 0) {
                next.put(other, at(to, item));
            }
        }
        next.remove(spell);
        next.put(spell, at(slot, item(places, spell)));
        return Collections.unmodifiableMap(next);
    }

    /** Takes a spell out of its slot: it is hidden, or it would come back by itself. A function is simply gone. */
    public static <K> Map<K, Place> remove(List<K> spells, Map<K, Place> places, Predicate<K> fixed, K spell) {
        Map<K, Place> next = settled(spells, places, SkillAssignment.assign(spells, places, fixed));
        next.remove(spell);
        if (!fixed.test(spell)) {
            next.put(spell, Place.HIDDEN);
        }
        return Collections.unmodifiableMap(next);
    }

    /** A hidden spell takes part again: in the first free slot, or without one if all are taken. */
    public static <K> Map<K, Place> show(List<K> spells, Map<K, Place> places, Predicate<K> fixed, K spell, boolean[] shown) {
        int[] before = SkillAssignment.assign(spells, places, fixed);
        int free = firstFree(before, shown);
        if (free >= 0) {
            return put(spells, places, fixed, spell, free, shown);
        }
        Map<K, Place> next = settled(spells, places, before);
        next.remove(spell);
        return Collections.unmodifiableMap(next);
    }

    /** The spells that are there fill the slots in their usual order again. Hidden ones stay hidden, functions and spells that are not there keep their places. */
    public static <K> Map<K, Place> automatic(List<K> spells, Map<K, Place> places, Predicate<K> fixed) {
        Map<K, Place> next = new LinkedHashMap<>(places);
        next.entrySet().removeIf(e -> !e.getValue().hidden() && !fixed.test(e.getKey()) && spells.contains(e.getKey()));
        return Collections.unmodifiableMap(next);
    }

    /** Another item for a function that has a slot. */
    public static <K> Map<K, Place> withItem(Map<K, Place> places, K spell, String item) {
        Map<K, Place> next = new LinkedHashMap<>(places);
        next.computeIfPresent(spell, (key, place) -> new Place(place.bar(), place.slot(), item));
        return Collections.unmodifiableMap(next);
    }

    /** The first free slot in a bar the player sees, else in another one; {@link SkillAssignment#FREE}: all are taken. */
    public static int firstFree(int[] assigned, boolean[] shown) {
        int slot = firstFree(assigned, shown, true);
        return slot >= 0 ? slot : firstFree(assigned, shown, false);
    }

    /** @param visible in one of the bars the player sees, else in one of the others */
    public static int firstFree(int[] assigned, boolean[] shown, boolean visible) {
        for (int slot = 0; slot < assigned.length; slot++) {
            if (assigned[slot] == SkillAssignment.FREE && shown[slot / SkillAssignment.SLOTS] == visible) {
                return slot;
            }
        }
        return SkillAssignment.FREE;
    }

    /** The first slot this spell is in; {@link SkillAssignment#FREE}: none. */
    public static <K> int slotOf(List<K> spells, int[] assigned, K spell) {
        for (int slot = 0; slot < assigned.length; slot++) {
            if (assigned[slot] != SkillAssignment.FREE && spells.get(assigned[slot]).equals(spell)) {
                return slot;
            }
        }
        return SkillAssignment.FREE;
    }

    /** The places with the slots of the spells that have none of their own, as if those had been given first. */
    private static <K> Map<K, Place> settled(List<K> spells, Map<K, Place> places, int[] assigned) {
        Map<K, Place> next = new LinkedHashMap<>();
        for (int slot = 0; slot < assigned.length; slot++) {
            if (assigned[slot] != SkillAssignment.FREE) {
                K spell = spells.get(assigned[slot]);
                if (!places.containsKey(spell)) {
                    next.putIfAbsent(spell, at(slot, ""));
                }
            }
        }
        next.putAll(places);
        return next;
    }

    private static <K> String item(Map<K, Place> places, K spell) {
        Place place = places.get(spell);
        return place != null ? place.item() : "";
    }

    private static Place at(int slot, String item) {
        return new Place(slot / SkillAssignment.SLOTS + 1, slot % SkillAssignment.SLOTS + 1, item);
    }
}
