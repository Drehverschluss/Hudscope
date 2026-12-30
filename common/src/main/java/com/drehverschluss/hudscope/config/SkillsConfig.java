package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellKey;
import java.util.List;
import java.util.Map;

/** Where the player put his spells ({@code config/hudscope/skills.json}). Read together with {@link HudscopeConfig}. */
public final class SkillsConfig {
    private static final String SECTION = "skills";

    public static final ConfigKey.SpellPlaces PLACES = new ConfigKey.SpellPlaces(SECTION, "places",
            "the spells with a place of their own. All others fill the free slots in their usual order. Every entry has:",
            "mod: id of the spell mod, \"spell_engine\" or \"irons_spellbooks\",",
            "spell: id of the spell (spells you do not have right now, or of mods that are not installed, are kept),",
            "bar: 1 to " + SkillAssignment.BARS + " (1 is the bar in the belt, the only one that is shown so far), and slot: 1 to " + SkillAssignment.SLOTS + ",",
            "or instead of bar and slot \"hidden\": true, then the spell is never shown.",
            "Two spells may have the same slot. If you have both at once, the one further down in the list gets it and the other one a free slot.");

    public static final ConfigSpec SPEC = new ConfigSpec("skills",
            List.of("Hudscope skills: which spell is in which slot of the skill row.",
                    "Entries that cannot be used are removed. If that happens, or the file is not valid JSON, the old file is kept as skills.json.bak.",
                    "Read again on /hudscope reload and when the resources are reloaded (F3+T)."),
            List.of(new ConfigSpec.Section(SECTION, "The places of the spells.")),
            List.of(PLACES));

    private static final JsonConfigFile FILE = new JsonConfigFile(SPEC);
    private static volatile Map<SpellKey, Place> places = PLACES.defaultValue();

    private SkillsConfig() {}

    /** The places in the order in which they were given; a new map after every change. */
    public static Map<SpellKey, Place> places() {
        return places;
    }

    static synchronized JsonConfigFile.Result load() {
        JsonConfigFile.Result result = FILE.load();
        Map<SpellKey, Place> loaded = result.values().get(PLACES);
        // the order counts too
        if (!List.copyOf(loaded.entrySet()).equals(List.copyOf(places.entrySet()))) {
            places = loaded;
            Constants.LOG.info("Hudscope config {}: {}", SPEC.displayPath(), PLACES.show(loaded));
        }
        return result;
    }
}
