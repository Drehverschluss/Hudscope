package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.drehverschluss.hudscope.skill.SpellKey;
import java.util.List;
import java.util.Map;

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
    private static volatile ConfigValues values = ConfigValues.defaults(SPEC);
    /** What is written in the file. */
    private static ConfigValues inFile = values;

    private SkillsConfig() {}

    /** The places in the order in which they were given; a new map after every change. */
    public static Map<SpellKey, Place> places() {
        return values.get(PLACES);
    }

    /** The keys of single spells; a new map after every change. */
    public static Map<SpellKey, SpellBinding> keys() {
        return values.get(KEYS);
    }

    /** A continuous spell runs from one press to the next instead of while the key is held. */
    public static boolean pressOnce(SpellKey spell) {
        return values.get(PRESS_ONCE).contains(spell);
    }

    /** Everything in the file as it is in effect now. */
    public static ConfigValues values() {
        return values;
    }

    /** Puts these values in effect at once, without writing them ({@link #save}). */
    public static synchronized void preview(ConfigValues next) {
        values = next;
    }

    /** Writes what is in effect, if anything changed. @return false: not possible (logged) */
    public static synchronized boolean save() {
        if (sameOrder(values.get(PLACES), inFile.get(PLACES)) && values.changesFrom(inFile).isEmpty()) {
            return true;
        }
        if (!FILE.save(values)) {
            return false;
        }
        inFile = values;
        Constants.LOG.info("Hudscope config {}: saved, {}", SPEC.displayPath(), PLACES.show(values.get(PLACES)));
        return true;
    }

    static synchronized JsonConfigFile.Result load() {
        JsonConfigFile.Result result = FILE.load();
        ConfigValues loaded = result.values();
        inFile = loaded;
        // a map that did not change stays the same object
        if (sameOrder(loaded.get(PLACES), places())) {
            loaded = loaded.with(PLACES, places());
        } else {
            Constants.LOG.info("Hudscope config {}: {}", SPEC.displayPath(), PLACES.show(loaded.get(PLACES)));
        }
        if (loaded.get(KEYS).equals(keys())) {
            loaded = loaded.with(KEYS, keys());
        } else {
            Constants.LOG.info("Hudscope config {}: {}", SPEC.displayPath(), KEYS.show(loaded.get(KEYS)));
        }
        values = loaded;
        return result;
    }

    /** The same places given in the same order: the order says who gets a slot that two spells have. */
    private static boolean sameOrder(Map<SpellKey, Place> a, Map<SpellKey, Place> b) {
        return List.copyOf(a.entrySet()).equals(List.copyOf(b.entrySet()));
    }
}
