package com.drehverschluss.hudscope.config;

import java.util.List;

/** What a server can set for its players, each on its own ({@code server.json}, section {@code locked}). */
public enum HudArea {
    /** Places and sizes of the parts of Hudscope. */
    LAYOUT("layout"),
    /** Displays of the game and other mods. */
    DISPLAYS("displays"),
    /** Which theme is shown, and its decorations. Whether they move stays with the player. */
    THEME("theme");

    private final String key;

    HudArea(String key) {
        this.key = key;
    }

    /** Name in the file, the command and the language keys. */
    public String key() {
        return key;
    }

    /** The settings that belong to it. */
    public List<ConfigKey<?>> keys() {
        return switch (this) {
            case LAYOUT -> HudscopeConfig.layoutKeys();
            case DISPLAYS -> List.of(HudscopeConfig.HIDDEN_LAYERS, HudscopeConfig.LAYERS);
            case THEME -> List.of(HudscopeConfig.THEME_DEFAULT, HudscopeConfig.THEME_BY_DIMENSION, HudscopeConfig.THEME_DIMENSIONS,
                    HudscopeConfig.THEME_DECORATIONS);
        };
    }

    /** The area of a setting; null: it always stays with the player. */
    public static HudArea of(ConfigKey<?> key) {
        for (HudArea area : values()) {
            if (area.keys().contains(key)) {
                return area;
            }
        }
        return null;
    }
}
