package com.drehverschluss.hudscope.config;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a server sets for its players: the content of {@code config/hudscope/server.json} on a dedicated server and what it sends. No client
 * class here, it runs on both sides.
 *
 * @param locked the areas the server sets; the others stay with the player
 * @param values its settings ({@link #SPEC}); those of areas that are not locked count for nothing
 */
public record ServerRules(Set<HudArea> locked, ConfigValues values) {
    private static final String LOCKED_SECTION = "locked";
    private static final Map<HudArea, ConfigKey.Bool> LOCKS = Map.of(
            HudArea.LAYOUT, new ConfigKey.Bool(LOCKED_SECTION, HudArea.LAYOUT.key(), false,
                    "true: every player sees the parts of Hudscope where the section layout puts them (and the effects as in effects)."),
            HudArea.DISPLAYS, new ConfigKey.Bool(LOCKED_SECTION, HudArea.DISPLAYS.key(), false,
                    "true: the displays of the game and other mods are as in the section layers."),
            HudArea.THEME, new ConfigKey.Bool(LOCKED_SECTION, HudArea.THEME.key(), false, "true: the theme is the one of the section theme."));

    public static final ConfigSpec SPEC = new ConfigSpec("server",
            List.of("What this server sets for the HUD of its players. Only read on a dedicated server; as long as nothing is locked, Hudscope changes nothing.",
                    "The easy way is in the game, as an operator (level 3): /hudscope server adopt takes your layout for all players,",
                    "/hudscope server lock and unlock, reload and status. After a change by hand: /hudscope server reload.",
                    "It counts only on this server. The own settings of the players are never touched and are back as soon as they leave.",
                    "The keys, the skill book and whether the skill bars 2 and 3 are shown always stay with the player."),
            List.of(new ConfigSpec.Section(LOCKED_SECTION, "What the server sets. false: the players choose it themselves."),
                    new ConfigSpec.Section(HudscopeConfig.LAYOUT_SECTION, "Where the parts of the HUD are, the same as the section layout of client.json. Empty: the default layout."),
                    new ConfigSpec.Section(HudscopeConfig.EFFECTS_SECTION, "The places of the effects, they belong to the layout."),
                    new ConfigSpec.Section(HudscopeConfig.LAYERS_SECTION, "HUD layers of the game and other mods. Layers of mods a player does not have are skipped."),
                    new ConfigSpec.Section(HudscopeConfig.THEME_SECTION, "The look of the HUD. A player who does not have the theme sees hudscope:forge.")),
            keys());

    /** Everything stays with the players. */
    public static final ServerRules NONE = new ServerRules(Set.of(), ConfigValues.defaults(SPEC));
    /** The largest layout a player may send (the game allows 32767 bytes), and the largest rules a server sends (the game: 1 MiB). */
    public static final int MOST_FROM_PLAYER = 32_000;
    public static final int MOST_FROM_SERVER = 512_000;

    public ServerRules {
        locked = Collections.unmodifiableSet(locked.isEmpty() ? EnumSet.noneOf(HudArea.class) : EnumSet.copyOf(locked));
    }

    private static List<ConfigKey<?>> keys() {
        List<ConfigKey<?>> keys = new ArrayList<>();
        for (HudArea area : HudArea.values()) {
            keys.add(LOCKS.get(area));
        }
        for (HudArea area : HudArea.values()) {
            keys.addAll(area.keys());
        }
        return keys;
    }

    /** From the file. */
    public static ServerRules of(ConfigValues values) {
        Set<HudArea> locked = EnumSet.noneOf(HudArea.class);
        LOCKS.forEach((area, key) -> {
            if (values.get(key)) {
                locked.add(area);
            }
        });
        return new ServerRules(locked, values);
    }

    public boolean locks(HudArea area) {
        return area != null && locked.contains(area);
    }

    /** The server has nothing of its own for this area, so a lock means the defaults. */
    public boolean atDefault(HudArea area) {
        return area.keys().stream().allMatch(key -> key.defaultValue().equals(values.get(key)));
    }

    public ServerRules lock(HudArea area, boolean lock) {
        return of(values.with(LOCKS.get(area), lock));
    }

    /** With the settings of these areas from a player, and these areas locked. */
    public ServerRules adopt(Collection<HudArea> areas, ConfigValues from) {
        ConfigValues next = values;
        for (HudArea area : areas) {
            next = next.with(LOCKS.get(area), true).take(from, area.keys());
        }
        for (ConfigKey.PlacementKey bar : HudscopeConfig.skillBarKeys()) {
            // whether a bar is shown stays with the player
            next = next.with(bar, next.get(bar).visibleLike(bar.defaultValue()));
        }
        return of(next);
    }

    // ------------------------------------------------------------------------------------------------ as bytes

    /** What a server sends: the locks and the settings of what is locked. */
    public byte[] toBytes() {
        List<ConfigKey<?>> sent = new ArrayList<>(LOCKS.values());
        locked.forEach(area -> sent.addAll(area.keys()));
        return bytes(values, sent);
    }

    /** What a player sends: only the settings of these areas. */
    public static byte[] toBytes(Collection<HudArea> areas, ConfigValues values) {
        List<ConfigKey<?>> sent = new ArrayList<>();
        areas.forEach(area -> sent.addAll(area.keys()));
        return bytes(values, sent);
    }

    private static byte[] bytes(ConfigValues values, List<ConfigKey<?>> keys) {
        return ConfigReader.plain(values, keys).toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Reads what the other side sent, checked like the file. Single wrong values are put right.
     *
     * @param most     more bytes than this are not read
     * @param warnings gets a line for everything that was put right
     * @return null: not usable at all
     */
    public static ServerRules fromBytes(byte[] data, int most, List<String> warnings) {
        if (data.length > most) {
            warnings.add(data.length + " bytes are too many, at most " + most);
            return null;
        }
        try {
            JsonObject raw = new Gson().fromJson(new String(data, StandardCharsets.UTF_8), JsonObject.class);
            if (raw == null) {
                warnings.add("empty");
                return null;
            }
            ConfigReader.Result result = ConfigReader.read(SPEC, raw, true);
            warnings.addAll(result.warnings());
            return of(result.values());
        } catch (RuntimeException | StackOverflowError e) {
            // brackets nested without end
            warnings.add(JsonConfigFile.detail(e));
            return null;
        }
    }
}
