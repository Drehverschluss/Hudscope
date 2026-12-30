package com.drehverschluss.hudscope.skill;

/**
 * A key the player gave to a spell itself, wherever it is.
 *
 * @param key      name of the key as in the {@code options.txt}, e.g. {@code key.keyboard.r} or {@code key.mouse.4}
 * @param modifier {@code SHIFT}, {@code CONTROL}, {@code ALT}, or empty for none
 */
public record SpellBinding(String key, String modifier) {
    @Override
    public String toString() {
        return modifier.isEmpty() ? key : modifier + " + " + key;
    }
}
