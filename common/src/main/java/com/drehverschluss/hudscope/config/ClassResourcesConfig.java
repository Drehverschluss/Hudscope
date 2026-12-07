package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.Constants;
import java.nio.file.Path;
import java.util.List;

/**
 * The class resources ({@code config/hudscope/class_resources.json}): status effects whose level is shown as a number on their icon
 * above the belt. Read together with {@link HudscopeConfig}.
 */
public final class ClassResourcesConfig {
    private static final String SECTION = "classResources";

    public static final ConfigKey.ResourceList ENTRIES = new ConfigKey.ResourceList(SECTION, "entries", List.of(
            new ClassResource("wizards:arcane_charge", 3, false),
            new ClassResource("berserker_rpg:rage", 10, true),
            new ClassResource("forcemaster_rpg:arcane_overflow", 10, false),
            new ClassResource("rogues:slice_and_dice", 10, true),
            new ClassResource("stormcaller:stored_charge", 5, false),
            new ClassResource("paladins:blessed_strikes", 6, false)),
            "the effects, shown from left to right in this order. Every entry has:",
            "effect: id of the status effect (effects of mods that are not installed are skipped),",
            "maxStacks: the number of stacks turns gold at this many, 1 to " + ConfigKey.ResourceList.MAX_STACKS + ",",
            "showDuration: true shows the remaining seconds next to the icon.");

    public static final ConfigSpec SPEC = new ConfigSpec("class_resources",
            List.of("Hudscope class resources: status effects that stack, shown as icons with their stacks next to the cast bar.",
                    "Values that are out of range are set to the nearest allowed value, entries without a valid effect id are removed.",
                    "If values had to be changed, or the file is not valid JSON, the old file is kept as class_resources.json.bak.",
                    "Read again on /hudscope reload and when the resources are reloaded (F3+T)."),
            List.of(new ConfigSpec.Section(SECTION, "The list of class resources.")),
            List.of(ENTRIES));

    private static final JsonConfigFile FILE = new JsonConfigFile(SPEC);
    private static volatile List<ClassResource> entries = ENTRIES.defaultValue();

    private ClassResourcesConfig() {}

    /** The entries of the file; a new list after every change. */
    public static List<ClassResource> entries() {
        return entries;
    }

    public static Path path() {
        return FILE.path();
    }

    static synchronized JsonConfigFile.Result load() {
        JsonConfigFile.Result result = FILE.load();
        List<ClassResource> loaded = result.values().get(ENTRIES);
        if (!loaded.equals(entries)) {
            entries = loaded;
            Constants.LOG.info("Hudscope config {}: {}", SPEC.displayPath(), ENTRIES.show(loaded));
        }
        return result;
    }
}
