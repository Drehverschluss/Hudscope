package com.drehverschluss.hudscope.hud.effect;

import com.drehverschluss.hudscope.state.HudState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Which effect has which place on one side. Where the places are: {@link EffectBlock}.
 * <ul>
 *     <li>An effect keeps its place; new ones go to the end, so the oldest stay in the first row.</li>
 *     <li>The place of an effect that ran out stays free for a moment. If the effect comes back (many are renewed all the time), it
 *     gets its place again and nothing moves. After that the later ones close the gap.</li>
 *     <li>Too many effects: the last place counts the ones without a place. A new effect always gets a place: it takes the one of
 *     the effect that matters least right now (infinite or from a beacon, else the longest remaining time). The others stay.</li>
 * </ul>
 */
final class EffectPlaces {
    /** How long the place of an ended effect stays free. */
    static final long HOLD_MS = 2000;
    /** An effect that has this many ticks more than before was extended. */
    private static final int MIN_EXTENSION = 20;

    /** An effect and how its place is drawn ({@link EffectRenderer}). */
    static final class Entry {
        HudState.Effect effect;
        /** Longest remaining time since the effect appeared or was extended: the full time bar. */
        private int longest;
        /** When the effect ended, 0: active. */
        private long endedAt;
        private boolean seen;

        /** Place in the last frame, -1: none. */
        int lastPlace = -1;
        /** Start of the last change of the place and the distance it slides. */
        long movedAt;
        int slide;

        private Entry(HudState.Effect effect) {
            this.effect = effect;
            this.longest = full(effect);
        }

        private static int full(HudState.Effect effect) {
            return Math.max(effect.ticksLeft(), effect.fullTicks());
        }

        /**
         * A longer time or another level starts a new full bar. The server corrects the time of every effect regularly, and after lag it
         * is a little longer than expected; such small steps do not count.
         */
        private void renew(HudState.Effect next) {
            int before = effect.ticksLeft();
            int tolerance = Math.max(MIN_EXTENSION, before / 10);
            if (!active() || before < 0 || next.level() != effect.level() || next.ticksLeft() > longest || next.ticksLeft() > before + tolerance) {
                longest = full(next);
            }
            effect = next;
        }

        /** Filled share of the time bar, 0-1. Not for infinite effects. */
        float timeLeft() {
            return longest > 0 ? Math.min(1f, (float) effect.ticksLeft() / longest) : 0f;
        }

        boolean active() {
            return endedAt == 0;
        }

        /** The higher, the sooner the effect loses its place. */
        private int rank() {
            return effect.ticksLeft() < 0 || effect.ambient() ? Integer.MAX_VALUE : effect.ticksLeft();
        }
    }

    private final List<Entry> places = new ArrayList<>();
    private final List<Entry> waiting = new ArrayList<>();

    /** The entries by place, also ended ones whose place is still free. */
    List<Entry> places() {
        return places;
    }

    /** Effects without a place. */
    int waiting() {
        return waiting.size();
    }

    void clear() {
        places.clear();
        waiting.clear();
    }

    /** @param capacity number of places, including the one for the number of waiting effects */
    void update(List<HudState.Effect> active, int capacity, long now) {
        List<Entry> added = match(active, now);
        int limit = active.size() > capacity ? capacity - 1 : capacity;
        Entry newest = null;
        for (Entry entry : added) {
            newest = entry;
            int free;
            if (places.size() < limit) {
                places.add(entry);
            } else if ((free = firstFree()) >= 0) {
                places.set(free, entry);
            } else {
                waiting.add(places.set(leastImportant(null), entry));
            }
        }
        // the last place is needed for the number, or there are fewer rows now: its effect moves to the place that gets free
        while (places.size() > limit) {
            int free = firstFree();
            if (free < 0) {
                free = leastImportant(newest);
                waiting.add(places.get(free));
            }
            Entry last = places.removeLast();
            if (free < places.size()) {
                places.set(free, last);
            }
        }
        while (!waiting.isEmpty() && (places.size() < limit || firstFree() >= 0)) {
            Entry next = waiting.stream().min(Comparator.comparingInt(Entry::rank)).orElseThrow();
            waiting.remove(next);
            int free = firstFree();
            if (free >= 0) {
                places.set(free, next);
            } else {
                places.add(next);
            }
        }
        waiting.forEach(entry -> entry.lastPlace = -1);
    }

    /** Takes over the new values, marks ended effects and drops those whose time is over. @return the new effects, longest first */
    private List<Entry> match(List<HudState.Effect> active, long now) {
        places.forEach(entry -> entry.seen = false);
        waiting.forEach(entry -> entry.seen = false);
        List<Entry> added = new ArrayList<>();
        for (HudState.Effect effect : active) {
            Entry entry = find(effect);
            if (entry == null) {
                added.add(new Entry(effect));
                continue;
            }
            entry.renew(effect);
            if (!entry.active()) {
                entry.endedAt = 0;
                entry.lastPlace = -1;
            }
            entry.seen = true;
        }
        waiting.removeIf(entry -> !entry.seen);
        for (Entry entry : places) {
            if (!entry.seen && entry.active()) {
                entry.endedAt = now;
            }
        }
        boolean anyActive = places.stream().anyMatch(Entry::active);
        places.removeIf(entry -> !entry.active() && (!anyActive || now - entry.endedAt >= HOLD_MS));
        added.sort(Comparator.comparingInt(Entry::rank).reversed().thenComparing(entry -> entry.effect.effect().getRegisteredName()));
        return added;
    }

    private Entry find(HudState.Effect effect) {
        for (Entry entry : places) {
            if (entry.effect.effect().equals(effect.effect())) {
                return entry;
            }
        }
        for (Entry entry : waiting) {
            if (entry.effect.effect().equals(effect.effect())) {
                return entry;
            }
        }
        return null;
    }

    /** First place of an ended effect, -1: none. */
    private int firstFree() {
        for (int i = 0; i < places.size(); i++) {
            if (!places.get(i).active()) {
                return i;
            }
        }
        return -1;
    }

    /** @param keep this one only if there is no other */
    private int leastImportant(Entry keep) {
        int found = -1;
        for (int i = 0; i < places.size(); i++) {
            Entry entry = places.get(i);
            if (entry != keep && (found < 0 || entry.rank() > places.get(found).rank())) {
                found = i;
            }
        }
        return Math.max(0, found);
    }
}
