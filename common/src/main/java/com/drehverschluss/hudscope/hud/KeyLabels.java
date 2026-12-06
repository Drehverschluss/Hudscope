package com.drehverschluss.hudscope.hud;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.resources.language.I18n;

/**
 * Short names of keys for the {@link PixelFont}, at most {@link #MAX} characters: mouse buttons as symbol, frequent long
 * names from the language file ({@code hudscope.key.<name>}), everything else the name of the key on the player's keyboard.
 */
public final class KeyLabels {
    public static final int MAX = 3;

    private static final String KEYBOARD = "key.keyboard.";
    private static final String MOUSE = "key.mouse.";
    private static final String KEYPAD = "keypad.";

    private KeyLabels() {}

    /** Label of the bound key, empty if there is none. */
    public static String of(KeyMapping mapping) {
        if (mapping == null || mapping.isUnbound()) {
            return "";
        }
        String id = mapping.saveString();
        String name = InputConstants.getKey(id).getDisplayName().getString();
        String label = label(id, name);
        // NeoForge allows key combinations and then shows "SHIFT + X" instead of "X": one sign for the modifier
        String full = mapping.getTranslatedKeyMessage().getString();
        if (full.length() > name.length() && full.endsWith(name)) {
            label = modifier(full) + label;
        }
        return label.length() > MAX ? label.substring(0, MAX) : label;
    }

    private static String label(String id, String name) {
        switch (id) {
            case "key.mouse.left":
                return String.valueOf(PixelFont.MOUSE_LEFT);
            case "key.mouse.right":
                return String.valueOf(PixelFont.MOUSE_RIGHT);
            case "key.mouse.middle":
                return String.valueOf(PixelFont.MOUSE_MIDDLE);
            default:
        }
        if (id.startsWith(MOUSE)) {
            return "M" + id.substring(MOUSE.length());
        }
        if (!id.startsWith(KEYBOARD)) {
            return drawable(name);
        }
        String key = id.substring(KEYBOARD.length());
        String shortName = "hudscope.key." + key;
        if (I18n.exists(shortName)) {
            return drawable(I18n.get(shortName));
        }
        if (key.startsWith(KEYPAD) && key.length() == KEYPAD.length() + 1) {
            return "N" + key.substring(KEYPAD.length());
        }
        String label = drawable(name);
        // a name without any drawable character (e.g. Cyrillic keyboards): the place on a US keyboard
        return !label.isEmpty() ? label : drawable(key);
    }

    private static String modifier(String full) {
        String text = full.toLowerCase(Locale.ROOT);
        return text.startsWith("shift") || text.startsWith("umschalt") ? "↑" : drawable(full.substring(0, 1));
    }

    /** Capital letters, without the characters the font does not have. */
    private static String drawable(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toUpperCase(Locale.ROOT).toCharArray()) {
            if (c != ' ' && PixelFont.has(c)) {
                out.append(c);
            }
        }
        return out.toString();
    }
}
