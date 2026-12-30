package com.drehverschluss.hudscope.skill;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Which spell is in which slot. The spells the player has right now go to the places he gave them, the others fill the free slots in their
 * order:
 * <ul>
 *     <li>Two spells may have the same place if they are not there at the same time (staff and bow). If both are there, the one that was put
 *     there last gets it and the other one moves to the first free slot.</li>
 *     <li>Then the spells without a place fill the free slots. Without any places the order of the spells stays as it is.</li>
 *     <li>Hidden spells get no slot.</li>
 *     <li>Functions of the controls screen only get the slot the player gave them, never another one.</li>
 *     <li>A spell that is there twice (staff and book) uses its place once, the second one counts as a spell without a place.</li>
 * </ul>
 * Plain Java without Minecraft classes, so it can be tested alone.
 */
public final class SkillAssignment {
    public static final int BARS = 3;
    public static final int SLOTS = 9;
    /** No spell in this slot. */
    public static final int FREE = -1;

    private SkillAssignment() {}

    /**
     * @param spells the spells that are there, in the order in which they fill the slots
     * @param places the places of spells, whether they are there or not, in the order in which they were given
     * @return for every slot of every bar (bar 1 first) the index in {@code spells} or {@link #FREE}; spells beyond the last slot are left out
     */
    public static <K> int[] assign(List<K> spells, Map<K, Place> places) {
        return assign(spells, places, spell -> false);
    }

    /** @param fixed what gets no slot if it has none of its own, or if that one is taken */
    public static <K> int[] assign(List<K> spells, Map<K, Place> places, Predicate<K> fixed) {
        int[] slots = new int[BARS * SLOTS];
        Arrays.fill(slots, FREE);

        Map<K, Integer> placed = new HashMap<>();
        List<Integer> others = new ArrayList<>();
        for (int i = 0; i < spells.size(); i++) {
            Place place = places.get(spells.get(i));
            if (place == null && fixed.test(spells.get(i))) {
                continue;
            }
            if (place == null || !place.hidden() && placed.putIfAbsent(spells.get(i), i) != null) {
                others.add(i);
            }
        }

        Deque<Integer> waiting = new ArrayDeque<>();
        for (K spell : new ArrayList<>(places.keySet()).reversed()) {
            Integer i = placed.get(spell);
            if (i == null) {
                continue;
            }
            int slot = places.get(spell).index();
            if (slots[slot] == FREE) {
                slots[slot] = i;
            } else if (!fixed.test(spell)) {
                waiting.addFirst(i);
            }
        }

        waiting.addAll(others);
        for (int slot = 0; slot < slots.length && !waiting.isEmpty(); slot++) {
            if (slots[slot] == FREE) {
                slots[slot] = waiting.removeFirst();
            }
        }
        return slots;
    }
}
