package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.HudState.Skills.Slot;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.world.entity.player.Player;

/**
 * The skill row of the belt: the spells of all {@link SkillSource}s in their slots ({@link SkillAssignment}, the places are in
 * {@link SkillsConfig}). Without places the sources follow each other in their order. The slots of the bars 2 and 3 are not shown yet.
 */
public final class SkillBar {
    /** No spell mod: no skill row, flat belt. */
    public static final SkillBar NONE = new SkillBar(List.of());

    private final List<SkillSource> sources;
    private final Begun[] casts;
    private int begun;

    private List<SpellKey> seenSpells = List.of();
    private Map<SpellKey, Place> seenPlaces;
    private int[] assigned = {};

    /** The cast of a source at the last tick and the number of its start; the highest number started last. */
    private record Begun(HudState.Cast cast, int number) {}

    public SkillBar(List<SkillSource> sources) {
        this.sources = List.copyOf(sources);
        casts = new Begun[sources.size()];
    }

    public boolean isEmpty() {
        return sources.isEmpty();
    }

    /** The belt has the skill row before anything is read. */
    public boolean alwaysRow() {
        return sources.stream().anyMatch(SkillSource::alwaysRow);
    }

    /** Values for this tick. */
    public HudState.Skills read(Player player) {
        if (sources.isEmpty()) {
            return HudState.Skills.ABSENT;
        }
        boolean row = false;
        List<Slot> spells = new ArrayList<>();
        HudState.Message message = null;
        Begun shown = null;
        String target = "";
        for (int i = 0; i < casts.length; i++) {
            SkillSource.Spells read = sources.get(i).read(player);
            row |= read.row();
            for (Slot slot : read.slots()) {
                spells.add(read.cast() != null && read.cast().spell().equals(slot.spell()) ? casting(slot) : slot);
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
        return new HudState.Skills(row, belt(spells), shown != null ? shown.cast : null, message, target);
    }

    /** A cast that was not there at the last tick, is of another spell or starts again gets a new number. */
    private Begun follow(Begun before, HudState.Cast cast) {
        if (cast == null) {
            return null;
        }
        boolean same = before != null && before.cast.spell().equals(cast.spell()) && before.cast.ratio() <= cast.ratio();
        return new Begun(cast, same ? before.number : ++begun);
    }

    private static Slot casting(Slot s) {
        return new Slot(s.mod(), s.spell(), s.icon(), s.key(), s.origin(), s.cooldown(), s.cooldownTicks(), s.charges(), s.selected(), true, s.bypassed());
    }

    /** The slots of bar 1 up to the last filled one. */
    private List<Slot> belt(List<Slot> spells) {
        List<SpellKey> keys = new ArrayList<>(spells.size());
        for (Slot slot : spells) {
            keys.add(new SpellKey(slot.mod(), slot.spell()));
        }
        Map<SpellKey, Place> places = SkillsConfig.places();
        if (places != seenPlaces || !keys.equals(seenSpells)) {
            seenPlaces = places;
            seenSpells = keys;
            assigned = SkillAssignment.assign(keys, places);
        }
        int size = Layout.SKILLS;
        while (size > 0 && assigned[size - 1] == SkillAssignment.FREE) {
            size--;
        }
        List<Slot> belt = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            belt.add(assigned[i] == SkillAssignment.FREE ? Slot.FREE : spells.get(assigned[i]));
        }
        return List.copyOf(belt);
    }

    /** Remaining cooldown of a slot of the current tick for this frame, 0-1. */
    public float cooldown(Slot slot, float partialTick) {
        for (SkillSource source : sources) {
            if (source.mod().equals(slot.mod())) {
                return source.cooldown(slot.spell(), partialTick);
            }
        }
        return slot.cooldown();
    }
}
