package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.drehverschluss.hudscope.skill.SpellKey;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Where the player put his spells, and the keys he gave them ({@code config/hudscope/skills.json}). Read together with {@link HudscopeConfig}. */
public final class SkillsConfig {
    private static final String SECTION = "skills";

    public static final ConfigKey.SpellPlaces PLACES = new ConfigKey.SpellPlaces(SECTION, "places",
            "the spells with a place of their own. All others fill the free slots of the bars 1, 2 and 3 in their usual order. Every entry has:",
            "mod: id of the spell mod, \"spell_engine\" or \"irons_spellbooks\",",
            "spell: id of the spell (spells you do not have right now, or of mods that are not installed, are kept),",
            "bar: 1 to " + SkillAssignment.BARS + " (1 is the bar in the belt, 2 and 3 are shown in the layout editor), and slot: 1 to " + SkillAssignment.SLOTS + ",",
            "or instead of bar and slot \"hidden\": true, then the spell is never shown.",
            "Two spells may have the same slot. If you have both at once, the one further down in the list gets it and the other one a free slot.",
            "Instead of mod and spell an entry can have control: the name of a function in the controls of the game as in the options.txt, without the",
            "\"key_\" at the beginning (\"key.inventory\"). Its slot then does the same as its key, also if it has none. item: id of the item shown for it.");
    public static final ConfigKey.SpellBindings KEYS = new ConfigKey.SpellBindings(SECTION, "keys",
            "keys of single spells: they cast the spell wherever it is, also if it has no slot. The keys of the slots are in the controls of the game.",
            "Every entry has mod and spell as above, key: the name of the key as in the options.txt (\"key.keyboard.r\", \"key.mouse.4\"),",
            "and if you like modifier: SHIFT, CONTROL or ALT.");
    public static final ConfigKey.SpellList PRESS_ONCE = new ConfigKey.SpellList(SECTION, "pressOnce",
            "continuous spells of Iron's Spells that start with one press of a key of Hudscope and end with the next one.",
            "All others run while you hold the key.");

    public static final ConfigSpec SPEC = new ConfigSpec("skills",
            List.of("Hudscope skills: which spell is in which slot of the skill bars, and keys of single spells.",
                    "Entries that cannot be used are removed. If that happens, or the file is not valid JSON, the old file is kept as skills.json.bak.",
                    "Read again on /hudscope reload and when the resources are reloaded (F3+T)."),
            List.of(new ConfigSpec.Section(SECTION, "The spells. Only in effect while skills.skillBook in client.json is true.")),
            List.of(PLACES, KEYS, PRESS_ONCE));

    private static final JsonConfigFile FILE = new JsonConfigFile(SPEC);
    private static volatile Map<SpellKey, Place> places = PLACES.defaultValue();
    private static volatile Map<SpellKey, SpellBinding> keys = KEYS.defaultValue();
    private static volatile Set<SpellKey> pressOnce = PRESS_ONCE.defaultValue();

    private SkillsConfig() {}

    /** The places in the order in which they were given; a new map after every change. */
    public static Map<SpellKey, Place> places() {
        return places;
    }

    /** The keys of single spells; a new map after every change. */
    public static Map<SpellKey, SpellBinding> keys() {
        return keys;
    }

    /** A continuous spell runs from one press to the next instead of while the key is held. */
    public static boolean pressOnce(SpellKey spell) {
        return pressOnce.contains(spell);
    }

    static synchronized JsonConfigFile.Result load() {
        JsonConfigFile.Result result = FILE.load();
        Map<SpellKey, Place> loaded = result.values().get(PLACES);
        // the order counts too
        if (!List.copyOf(loaded.entrySet()).equals(List.copyOf(places.entrySet()))) {
            places = loaded;
            Constants.LOG.info("Hudscope config {}: {}", SPEC.displayPath(), PLACES.show(loaded));
        }
        Map<SpellKey, SpellBinding> loadedKeys = result.values().get(KEYS);
        if (!loadedKeys.equals(keys)) {
            keys = loadedKeys;
            Constants.LOG.info("Hudscope config {}: {}", SPEC.displayPath(), KEYS.show(loadedKeys));
        }
        pressOnce = result.values().get(PRESS_ONCE);
        return result;
    }
}
