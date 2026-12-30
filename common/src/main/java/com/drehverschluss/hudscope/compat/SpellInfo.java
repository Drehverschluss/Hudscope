package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.Constants;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * What a spell mod says about a spell with the equipment the player wears right now, for the skill book. Hudscope calculates nothing itself.
 *
 * @param values short lines (damage, cooldown ...) in the order of the mod
 * @param text   the whole text of the mod, for the tooltip
 */
public record SpellInfo(List<Component> values, List<Component> text) {
    public static final SpellInfo NONE = new SpellInfo(List.of(), List.of());

    /** What failed already, so the log has it once. */
    private static final Set<String> REPORTED = new HashSet<>();

    /** Runs the code; if it fails, {@code otherwise}, and one line in the log for this spell. */
    public static <T> T ask(ResourceLocation spell, String what, Supplier<T> code, T otherwise) {
        try {
            return code.get();
        } catch (RuntimeException | LinkageError e) {
            if (REPORTED.add(spell + " " + what)) {
                Constants.LOG.warn("Hudscope skill book: {} of {} cannot be read and is left out", what, spell, e);
            }
            return otherwise;
        }
    }

    /** Collects the lines; one that fails is left out, the others stay. */
    public static final class Builder {
        private final ResourceLocation spell;
        private final List<Component> values = new ArrayList<>();
        private final List<Component> text = new ArrayList<>();

        public Builder(ResourceLocation spell) {
            this.spell = spell;
        }

        /** @param line null: the spell has no such value */
        public Builder value(String what, Supplier<? extends Component> line) {
            Component value = ask(spell, what, line::get, null);
            if (value != null) {
                values.add(value);
            }
            return this;
        }

        public Builder values(String what, Supplier<? extends List<? extends Component>> lines) {
            values.addAll(ask(spell, what, lines::get, List.of()));
            return this;
        }

        public Builder text(String what, Supplier<? extends List<? extends Component>> lines) {
            text.addAll(ask(spell, what, lines::get, List.of()));
            return this;
        }

        public SpellInfo build() {
            return new SpellInfo(List.copyOf(values), List.copyOf(text));
        }
    }
}
