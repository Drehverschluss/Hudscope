package com.drehverschluss.hudscope.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The colours of the code that belong to the look of a theme (ARGB). Colours with a meaning (skill origin, good and bad effects, the
 * liquids, XP, temperature) are the same in every theme. Keys in the {@code theme.json} ({@code "colors"}): {@code "#RRGGBB"} or
 * {@code "#AARRGGBB"}; a missing key takes the value of the fallback theme (and its fallback ...), at the end the one of "Forge".
 *
 * @param grooveEmpty        empty groove around the orbs
 * @param armorText          number in the armor shield
 * @param levelText          level in the medallion ({@code xp.medallion = RING} and {@code xp.style = BAR})
 * @param levelTextFilled    level on the green fill of the medallion
 * @param levelOutlineFilled its outline
 * @param textOutline        outline of all other numbers on the belt and of the pixel font
 * @param keyText            keys of the spells, remaining time of class resources
 * @param smallText          small numbers: "+N", remaining time of effects, key for rolling
 * @param effectLevelText    level of an effect
 * @param cooldownVeil       veil over a skill or an artifact on cooldown (with alpha)
 * @param effectBarEmpty     empty part of the time bar of an effect
 * @param skillBarFill       inside of the slots of the skill bars 2 and 3, which have no graphic behind them
 */
public record ThemeColors(int grooveEmpty, int armorText, int levelText, int levelTextFilled, int levelOutlineFilled, int textOutline, int keyText,
        int smallText, int effectLevelText, int cooldownVeil, int effectBarEmpty, int skillBarFill) {
    /** The colours of "Forge". */
    public static final ThemeColors FORGE = new ThemeColors(0xFF221915, 0xFFFFFFFF, 0xFF80FF20, 0xFFFFFFFF, 0xFF0C080A, 0xFF0E080E, 0xFFE6DCC8,
            0xFFFFFFFF, 0xFFFFE08A, 0x98080410, 0xFF0E080E, 0xFF20131D);

    private static final List<String> KEYS = List.of("grooveEmpty", "armorText", "levelText", "levelTextFilled", "levelOutlineFilled", "textOutline",
            "keyText", "smallText", "effectLevelText", "cooldownVeil", "effectBarEmpty", "skillBarFill");

    int[] values() {
        return new int[] {grooveEmpty, armorText, levelText, levelTextFilled, levelOutlineFilled, textOutline, keyText, smallText, effectLevelText,
                cooldownVeil, effectBarEmpty, skillBarFill};
    }

    /**
     * Reads the {@code "colors"} object: one value per key in the order of {@link #KEYS}, null where the theme sets none.
     *
     * @param problems gets one line per wrong or unknown key
     */
    static Integer[] read(JsonElement element, List<String> problems) {
        Integer[] v = new Integer[KEYS.size()];
        if (element == null) {
            return v;
        }
        if (!element.isJsonObject()) {
            problems.add("\"colors\" is not an object");
            return v;
        }
        JsonObject object = element.getAsJsonObject();
        List<String> unknown = new ArrayList<>(object.keySet());
        for (int i = 0; i < KEYS.size(); i++) {
            JsonElement value = object.get(KEYS.get(i));
            unknown.remove(KEYS.get(i));
            if (value == null) {
                continue;
            }
            Integer color = parse(value);
            if (color == null) {
                problems.add("colors." + KEYS.get(i) + " = " + value + " is not a colour (#RRGGBB or #AARRGGBB)");
            } else {
                v[i] = color;
            }
        }
        if (!unknown.isEmpty()) {
            problems.add("unknown colours " + unknown);
        }
        return v;
    }

    /**
     * The colours of a theme: for each key the first value set along {@code chain} (the theme, its fallback, ...), else the one of
     * {@link #FORGE}.
     */
    static ThemeColors resolve(List<Integer[]> chain) {
        int[] v = FORGE.values();
        for (int i = 0; i < v.length; i++) {
            for (Integer[] set : chain) {
                if (set[i] != null) {
                    v[i] = set[i];
                    break;
                }
            }
        }
        return new ThemeColors(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11]);
    }

    /** {@code "#RRGGBB"} (opaque) or {@code "#AARRGGBB"}; null: no colour. */
    static Integer parse(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            return null;
        }
        String text = value.getAsString().trim().toLowerCase(Locale.ROOT);
        if (!text.startsWith("#") || text.length() != 7 && text.length() != 9) {
            return null;
        }
        try {
            long parsed = Long.parseLong(text.substring(1), 16);
            return (int) (text.length() == 7 ? 0xFF000000L | parsed : parsed);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
