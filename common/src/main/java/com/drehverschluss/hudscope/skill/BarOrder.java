package com.drehverschluss.hudscope.skill;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Which skill bar is shown where, while the keys of bar 1 are shared: place 0 is the belt, the places 1 and 2 are the ones of the bars 2 and 3.
 * Another bar comes into the belt by changing places with the one that is there. Bars without anything in them never come into the belt.
 * <p>
 * A bar that only left the belt because it got empty (the weapon was put away) comes back as soon as it has something again. Once the player
 * changed the bar himself, his choice stays.
 * <p>
 * All bars are counted from 0. Plain Java without Minecraft classes, so it can be tested alone.
 */
public final class BarOrder {
    /** The bar at each place. */
    private final int[] bars = new int[SkillAssignment.BARS];
    /** The bars that left the belt by themselves since the player last changed it, the first one first. */
    private final List<Integer> away = new ArrayList<>();

    public BarOrder() {
        reset();
    }

    /** Every bar is at its own place. */
    public void reset() {
        Arrays.setAll(bars, i -> i);
        away.clear();
    }

    /** The bar at this place. */
    public int at(int place) {
        return bars[place];
    }

    /**
     * The key for changing the bar: the next one after the bar in the belt that has something in it, in turn.
     *
     * @return false: there is no other one
     */
    public boolean next(boolean[] filled) {
        return chosen(toNext(filled));
    }

    /** The player selected something in this bar: it comes into the belt. @return false: it is there already */
    public boolean bring(int bar) {
        return chosen(swap(bar));
    }

    private boolean chosen(boolean changed) {
        if (changed) {
            away.clear();
        }
        return changed;
    }

    private boolean toNext(boolean[] filled) {
        for (int i = 1; i < bars.length; i++) {
            int bar = (bars[0] + i) % bars.length;
            if (filled[bar]) {
                return swap(bar);
            }
        }
        return false;
    }

    /**
     * What happens by itself: a bar that left the belt because it was empty comes back once it has something again, the one that left first
     * before the others; and if the bar in the belt has nothing in it any more, the next one that has something takes its place.
     *
     * @return whether the bar in the belt changed
     */
    public boolean settle(boolean[] filled) {
        for (int i = 0; i < away.size(); i++) {
            int bar = away.get(i);
            if (filled[bar]) {
                away.subList(i, away.size()).clear();
                return swap(bar);
            }
        }
        int before = bars[0];
        if (filled[before] || !toNext(filled)) {
            return false;
        }
        away.add(before);
        return true;
    }

    /** Brings this bar into the belt; the one that was there takes its place. @return false: it is there already */
    private boolean swap(int bar) {
        for (int place = 1; place < bars.length; place++) {
            if (bars[place] == bar) {
                bars[place] = bars[0];
                bars[0] = bar;
                return true;
            }
        }
        return false;
    }
}
