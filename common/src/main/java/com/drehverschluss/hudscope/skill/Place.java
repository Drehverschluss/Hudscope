package com.drehverschluss.hudscope.skill;

/**
 * Where the player put a spell or a function of the controls screen: a slot of a skill bar, both counted from 1. Bar 1 is the one in the belt.
 *
 * @param bar  1 to {@link SkillAssignment#BARS}, 0: the spell is hidden
 * @param slot 1 to {@link SkillAssignment#SLOTS}, 0: the spell is hidden
 * @param item id of the item shown for a function, empty: a plain sign
 */
public record Place(int bar, int slot, String item) {
    /** The spell is not shown and never fills a free slot. */
    public static final Place HIDDEN = new Place(0, 0);

    public Place(int bar, int slot) {
        this(bar, slot, "");
    }

    public boolean hidden() {
        return bar == 0;
    }

    /** The place in a list of all slots of all bars, from 0. */
    int index() {
        return (bar - 1) * SkillAssignment.SLOTS + slot - 1;
    }
}
