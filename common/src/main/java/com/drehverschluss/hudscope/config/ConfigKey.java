package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.layer.LayerPlacement;
import com.drehverschluss.hudscope.layout.HudAnchor;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * One value of a Hudscope config file: where in the file it is ({@code section.name}), its default, its comment and
 * what is allowed (range, choices, id syntax). Code reads values only through these keys ({@link HudscopeConfig});
 * {@link ConfigReader} uses the rest to check and write the JSON file.
 * <p>
 * Adapted from the JSON config of Stormcaller (same author, MIT), without the server side.
 *
 * @param <T> type of the value
 */
public abstract class ConfigKey<T> {
    private final String section;
    private final String name;
    private final T defaultValue;
    private final List<String> comment;

    private ConfigKey(String section, String name, T defaultValue, String... comment) {
        this.section = section;
        this.name = name;
        this.defaultValue = defaultValue;
        this.comment = List.of(comment);
    }

    public String section() {
        return section;
    }

    public String name() {
        return name;
    }

    public T defaultValue() {
        return defaultValue;
    }

    /** Comment lines of this key (without default and range). */
    public List<String> comment() {
        return comment;
    }

    /** {@code section.name}, for log lines. */
    public String dotted() {
        return section + "." + name;
    }

    /** "Default 0.5, range 0.0 to 60.0." and the like, the last sentence of the comment in the file. */
    public abstract String defaultAndRange();

    /** The value as JSON. */
    public abstract JsonElement toJson(T value);

    /**
     * Reads a value of the file.
     *
     * @return the value to use and, if it had to be changed, why (null when the value was fine)
     */
    public abstract Checked<T> read(JsonElement element);

    /** Written to the file only when it differs from the default (the layout: only what the player moved). */
    public boolean sparse() {
        return false;
    }

    /** The value as text, for log lines. */
    public String show(T value) {
        return String.valueOf(value);
    }

    @Override
    public String toString() {
        return dotted();
    }

    /**
     * Result of {@link #read}.
     *
     * @param value   the value to use
     * @param message why it differs from the file, null if the value in the file was used as it is
     * @param warning true: a value of the user was lost or changed (warning and backup); false: only the spelling
     */
    public record Checked<T>(T value, String message, boolean warning) {
        static <T> Checked<T> ok(T value) {
            return new Checked<>(value, null, false);
        }

        static <T> Checked<T> warn(T value, String message) {
            return new Checked<>(value, message, true);
        }

        static <T> Checked<T> spelling(T value, String message) {
            return new Checked<>(value, message, false);
        }
    }

    Checked<T> wrongType(JsonElement element, String expected) {
        return Checked.warn(defaultValue, dotted() + " = " + element + " is not " + expected + ", using the default " + show(defaultValue));
    }

    private static JsonPrimitive primitive(JsonElement element) {
        return element != null && element.isJsonPrimitive() ? element.getAsJsonPrimitive() : null;
    }

    public static final class Bool extends ConfigKey<Boolean> {
        public Bool(String section, String name, boolean defaultValue, String... comment) {
            super(section, name, defaultValue, comment);
        }

        @Override
        public String defaultAndRange() {
            return "Default " + defaultValue() + ".";
        }

        @Override
        public JsonElement toJson(Boolean value) {
            return new JsonPrimitive(value);
        }

        @Override
        public Checked<Boolean> read(JsonElement element) {
            JsonPrimitive p = primitive(element);
            return p != null && p.isBoolean() ? Checked.ok(p.getAsBoolean()) : wrongType(element, "true or false");
        }
    }

    /**
     * How the config screen shows a number.
     *
     * @param min     left end of the slider
     * @param max     right end; a larger value of the file is kept until the slider is moved
     * @param step    distance of the values
     * @param percent 0.25 is shown as 25 %
     */
    public record Slider(double min, double max, double step, boolean percent) {}

    public static final class Int extends ConfigKey<Integer> {
        private final int min;
        private final int max;
        private Slider slider;

        public Int(String section, String name, int defaultValue, int min, int max, String... comment) {
            super(section, name, defaultValue, comment);
            this.min = min;
            this.max = max;
            this.slider = new Slider(min, max, 1, false);
        }

        /** The useful part of a large range for the slider of the config screen. */
        public Int slider(int from, int to) {
            slider = new Slider(from, to, 1, false);
            return this;
        }

        public Slider slider() {
            return slider;
        }

        @Override
        public String defaultAndRange() {
            return "Default " + defaultValue() + ", range " + min + " to " + max + ".";
        }

        @Override
        public JsonElement toJson(Integer value) {
            return new JsonPrimitive(value);
        }

        @Override
        public Checked<Integer> read(JsonElement element) {
            JsonPrimitive p = primitive(element);
            if (p == null || !p.isNumber()) {
                return wrongType(element, "a whole number");
            }
            BigDecimal number;
            try {
                number = p.getAsBigDecimal();
            } catch (NumberFormatException e) {
                // NaN, Infinity (lenient JSON)
                return wrongType(element, "a whole number");
            }
            if (number.stripTrailingZeros().scale() > 0) {
                return wrongType(element, "a whole number");
            }
            if (number.compareTo(BigDecimal.valueOf(min)) < 0 || number.compareTo(BigDecimal.valueOf(max)) > 0) {
                int clamped = number.compareTo(BigDecimal.valueOf(min)) < 0 ? min : max;
                return Checked.warn(clamped, dotted() + " = " + number.toPlainString() + " is out of range " + min + " to " + max + ", using " + clamped);
            }
            return Checked.ok(number.intValueExact());
        }
    }

    public static final class Num extends ConfigKey<Double> {
        private final double min;
        private final double max;
        private Slider slider;

        public Num(String section, String name, double defaultValue, double min, double max, String... comment) {
            super(section, name, defaultValue, comment);
            this.min = min;
            this.max = max;
            this.slider = new Slider(min, max, (max - min) / 100, false);
        }

        /** Range and steps of the slider in the config screen. */
        public Num slider(double from, double to, double step, boolean percent) {
            slider = new Slider(from, to, step, percent);
            return this;
        }

        public Slider slider() {
            return slider;
        }

        @Override
        public String defaultAndRange() {
            return "Default " + defaultValue() + ", range " + min + " to " + max + ".";
        }

        @Override
        public JsonElement toJson(Double value) {
            return new JsonPrimitive(value);
        }

        @Override
        public Checked<Double> read(JsonElement element) {
            JsonPrimitive p = primitive(element);
            if (p == null || !p.isNumber()) {
                return wrongType(element, "a number");
            }
            double value;
            try {
                value = p.getAsDouble();
            } catch (NumberFormatException e) {
                return wrongType(element, "a number");
            }
            if (Double.isNaN(value)) {
                return wrongType(element, "a number");
            }
            if (value < min || value > max) {
                double clamped = value < min ? min : max;
                return Checked.warn(clamped, dotted() + " = " + value + " is out of range " + min + " to " + max + ", using " + clamped);
            }
            return Checked.ok(value);
        }
    }

    /** An enum value, written with the name of the constant (read ignoring case). */
    public static final class Choice<E extends Enum<E>> extends ConfigKey<E> {
        private final List<E> allowed;

        public Choice(String section, String name, E defaultValue, String... comment) {
            super(section, name, defaultValue, comment);
            this.allowed = Arrays.asList(defaultValue.getDeclaringClass().getEnumConstants());
        }

        public List<E> allowed() {
            return allowed;
        }

        private String names() {
            return String.join(", ", allowed.stream().map(Enum::name).toList());
        }

        @Override
        public String defaultAndRange() {
            return "Default " + defaultValue().name() + ", allowed: " + names() + ".";
        }

        @Override
        public JsonElement toJson(E value) {
            return new JsonPrimitive(value.name());
        }

        @Override
        public Checked<E> read(JsonElement element) {
            JsonPrimitive p = primitive(element);
            if (p == null || !p.isString()) {
                return wrongType(element, "one of " + names());
            }
            String text = p.getAsString();
            for (E option : allowed) {
                if (option.name().equalsIgnoreCase(text)) {
                    return option.name().equals(text) ? Checked.ok(option)
                            : Checked.spelling(option, dotted() + " = \"" + text + "\" is written as \"" + option.name() + "\"");
                }
            }
            return Checked.warn(defaultValue(), dotted() + " = \"" + text + "\" is not one of " + names() + ", using "
                    + defaultValue().name());
        }

        @Override
        public String show(E value) {
            return value.name();
        }
    }

    /**
     * A list of ids ({@code namespace:path}). Entries that are not valid ids are dropped (warning); an entry without
     * namespace gets {@code minecraft:} and duplicates are dropped (both only spelling). Whether an id exists in the
     * game is not checked here (that depends on the installed mods).
     */
    public static final class IdList extends ConfigKey<List<ResourceLocation>> {
        public IdList(String section, String name, List<ResourceLocation> defaultValue, String... comment) {
            super(section, name, List.copyOf(defaultValue), comment);
        }

        @Override
        public String defaultAndRange() {
            return defaultValue().isEmpty() ? "Default: empty list." : "Default " + show(defaultValue()) + ".";
        }

        @Override
        public JsonElement toJson(List<ResourceLocation> value) {
            JsonArray array = new JsonArray();
            value.forEach(id -> array.add(id.toString()));
            return array;
        }

        @Override
        public Checked<List<ResourceLocation>> read(JsonElement element) {
            if (element == null || !element.isJsonArray()) {
                return wrongType(element, "a list of ids ([\"namespace:path\", ...])");
            }
            Set<ResourceLocation> ids = new LinkedHashSet<>();
            List<String> dropped = new ArrayList<>();
            boolean respelled = false;
            for (JsonElement entry : element.getAsJsonArray()) {
                JsonPrimitive p = primitive(entry);
                ResourceLocation id = p != null && p.isString() ? ResourceLocation.tryParse(p.getAsString().trim()) : null;
                if (id == null) {
                    dropped.add(String.valueOf(entry));
                    continue;
                }
                if (!ids.add(id) || !id.toString().equals(p.getAsString())) {
                    respelled = true;
                }
            }
            List<ResourceLocation> value = List.copyOf(ids);
            if (!dropped.isEmpty()) {
                return Checked.warn(value, dotted() + ": " + String.join(", ", dropped) + " is not a valid id (namespace:path), removed");
            }
            return respelled ? Checked.spelling(value, dotted() + " written as " + show(value)) : Checked.ok(value);
        }

        @Override
        public String show(List<ResourceLocation> value) {
            return "[" + String.join(", ", value.stream().map(ResourceLocation::toString).toList()) + "]";
        }
    }

    /**
     * A theme id ({@code namespace:id}). Whether the theme is loaded is not checked here (resource packs come and go): an id that is not
     * loaded stays in the file and shows the theme "Forge" (with a warning when it is used).
     */
    public static final class ThemeId extends ConfigKey<ResourceLocation> {
        public ThemeId(String section, String name, ResourceLocation defaultValue, String... comment) {
            super(section, name, defaultValue, comment);
        }

        @Override
        public String defaultAndRange() {
            return "Default \"" + defaultValue() + "\".";
        }

        @Override
        public JsonElement toJson(ResourceLocation value) {
            return new JsonPrimitive(value.toString());
        }

        @Override
        public Checked<ResourceLocation> read(JsonElement element) {
            JsonPrimitive p = primitive(element);
            ResourceLocation id = p != null && p.isString() ? ResourceLocation.tryParse(p.getAsString().trim()) : null;
            if (id == null) {
                return wrongType(element, "a theme id (\"namespace:id\")");
            }
            return id.toString().equals(p.getAsString()) ? Checked.ok(id) : Checked.spelling(id, dotted() + " written as \"" + id + "\"");
        }
    }

    /**
     * Pairs of ids, {@code "dimension": "theme"} in the file (a JSON object). Entries with an invalid id are dropped (warning); whether the
     * dimension or the theme exists is not checked here.
     */
    public static final class ThemeMap extends ConfigKey<Map<ResourceLocation, ResourceLocation>> {
        public ThemeMap(String section, String name, Map<ResourceLocation, ResourceLocation> defaultValue, String... comment) {
            super(section, name, java.util.Collections.unmodifiableMap(new LinkedHashMap<>(defaultValue)), comment);
        }

        @Override
        public String defaultAndRange() {
            return "Default " + show(defaultValue()) + ".";
        }

        @Override
        public JsonElement toJson(Map<ResourceLocation, ResourceLocation> value) {
            JsonObject object = new JsonObject();
            value.forEach((key, theme) -> object.addProperty(key.toString(), theme.toString()));
            return object;
        }

        @Override
        public Checked<Map<ResourceLocation, ResourceLocation>> read(JsonElement element) {
            if (element == null || !element.isJsonObject()) {
                return wrongType(element, "pairs of ids ({\"namespace:dimension\": \"namespace:theme\", ...})");
            }
            Map<ResourceLocation, ResourceLocation> pairs = new LinkedHashMap<>();
            List<String> dropped = new ArrayList<>();
            boolean respelled = false;
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                JsonPrimitive p = primitive(entry.getValue());
                ResourceLocation key = ResourceLocation.tryParse(entry.getKey().trim());
                ResourceLocation theme = p != null && p.isString() ? ResourceLocation.tryParse(p.getAsString().trim()) : null;
                if (key == null || theme == null) {
                    dropped.add("\"" + entry.getKey() + "\": " + entry.getValue());
                    continue;
                }
                pairs.put(key, theme);
                if (!key.toString().equals(entry.getKey()) || !theme.toString().equals(p.getAsString())) {
                    respelled = true;
                }
            }
            Map<ResourceLocation, ResourceLocation> value = java.util.Collections.unmodifiableMap(pairs);
            if (!dropped.isEmpty()) {
                return Checked.warn(value, dotted() + ": " + String.join(", ", dropped) + " is not a pair of valid ids (namespace:path), removed");
            }
            return respelled ? Checked.spelling(value, dotted() + " written as " + show(value)) : Checked.ok(value);
        }

        @Override
        public String show(Map<ResourceLocation, ResourceLocation> value) {
            return "{" + String.join(", ", value.entrySet().stream().map(e -> e.getKey() + " = " + e.getValue()).toList()) + "}";
        }
    }

    /**
     * Where a part of the HUD is ({@code layout.<part>}, phase 21): {@code {}} or missing is the default layout; {@code "x"}, {@code "y"}
     * the deviation from the default place (attached) or, with {@code "anchor"}, the offset from that screen anchor (detached);
     * {@code "hidden": true} for parts that may be hidden. Written only when it differs from the default ({@link #sparse}).
     */
    public static final class PlacementKey extends ConfigKey<com.drehverschluss.hudscope.layout.Placement> {
        private static final List<String> KNOWN = List.of("anchor", "x", "y", "scale", "overflow", "hidden", "layer");
        private static final String VERTICAL = "vertical";
        private final boolean hideable;
        /** The part may stand upright. */
        private final boolean turnable;

        public PlacementKey(String section, String name, boolean hideable, String... comment) {
            super(section, name, com.drehverschluss.hudscope.layout.Placement.DEFAULT, comment);
            this.hideable = hideable;
            this.turnable = false;
        }

        /** A skill bar: shown while something is in it, unless {@code hidden} says always (false) or never (true); across or upright. */
        public PlacementKey(String section, com.drehverschluss.hudscope.layout.HudPart bar, String... comment) {
            super(section, bar.key(), bar.standard(), comment);
            this.hideable = true;
            this.turnable = true;
        }

        @Override
        public boolean sparse() {
            return true;
        }

        @Override
        public String defaultAndRange() {
            if (turnable) {
                return "Default {} (shown while something is in it); hidden (true: never shown, false: always shown), vertical, anchor, x, y, scale (0.5 to 2), layer.";
            }
            return hideable ? "Default {} (on its place); anchor, x, y, scale (0.5 to 2), layer, hidden."
                    : "Default {} (on its place); anchor, x, y, scale (0.5 to 2), layer.";
        }

        @Override
        public JsonElement toJson(com.drehverschluss.hudscope.layout.Placement value) {
            JsonObject object = new JsonObject();
            if (value.anchor() != null) {
                object.addProperty("anchor", value.anchor().name());
            }
            if (value.x() != 0 || value.anchor() != null) {
                object.addProperty("x", value.x());
            }
            if (value.y() != 0 || value.anchor() != null) {
                object.addProperty("y", value.y());
            }
            if (value.scale() != 1) {
                // six digits: enough for thirds, which are sharp at GUI scale 3
                object.addProperty("scale", Math.round(value.scale() * 1e6) / 1e6);
            }
            if (value.overflow()) {
                object.addProperty("overflow", true);
            }
            if (!value.auto() && (turnable || value.hidden())) {
                object.addProperty("hidden", value.hidden());
            }
            if (value.vertical()) {
                object.addProperty(VERTICAL, true);
            }
            if (value.layer() != null) {
                object.addProperty("layer", value.layer());
            }
            return object;
        }

        @Override
        public Checked<com.drehverschluss.hudscope.layout.Placement> read(JsonElement element) {
            if (element == null || !element.isJsonObject()) {
                return wrongType(element, "a place ({\"x\": 0, \"y\": 0} or {\"anchor\": \"BOTTOM_LEFT\", \"x\": 4, \"y\": 0})");
            }
            JsonObject object = element.getAsJsonObject();
            List<String> problems = new ArrayList<>();
            for (String key : object.keySet()) {
                if (!KNOWN.contains(key) && !(turnable && key.equals(VERTICAL)) && !key.equals(ConfigSpec.COMMENT)) {
                    problems.add("unknown entry \"" + key + "\" removed (known: " + String.join(", ", KNOWN) + (turnable ? ", " + VERTICAL : "") + ")");
                }
            }
            com.drehverschluss.hudscope.layout.HudAnchor anchor = null;
            if (object.has("anchor")) {
                JsonPrimitive p = primitive(object.get("anchor"));
                String text = p != null && p.isString() ? p.getAsString().trim().toUpperCase(java.util.Locale.ROOT) : "";
                for (com.drehverschluss.hudscope.layout.HudAnchor a : com.drehverschluss.hudscope.layout.HudAnchor.values()) {
                    if (a.name().equals(text)) {
                        anchor = a;
                    }
                }
                if (anchor == null) {
                    problems.add("anchor " + object.get("anchor") + " is none of " + Arrays.toString(com.drehverschluss.hudscope.layout.HudAnchor.values())
                            + ", using the place on its parent");
                }
            }
            int x = whole(object, "x", problems);
            int y = whole(object, "y", problems);
            if (anchor == null && object.has("anchor")) {
                x = 0;
                y = 0;
            }
            boolean hidden = false;
            boolean auto = turnable;
            if (object.has("hidden")) {
                JsonPrimitive p = primitive(object.get("hidden"));
                if (p == null || !p.isBoolean()) {
                    problems.add("hidden = " + object.get("hidden") + " is not true or false, " + (turnable ? "removed" : "using false"));
                } else if (p.getAsBoolean() && !hideable) {
                    problems.add("this part cannot be hidden, hidden removed");
                } else {
                    hidden = p.getAsBoolean();
                    auto = false;
                }
            }
            com.drehverschluss.hudscope.layout.Placement value = new com.drehverschluss.hudscope.layout.Placement(anchor, x, y, hidden,
                    layer(object, problems), scale(object, problems), flag(object, "overflow", problems), turnable && flag(object, VERTICAL, problems), auto);
            return problems.isEmpty() ? Checked.ok(value) : Checked.warn(value, dotted() + ": " + String.join("; ", problems));
        }

        /** A size from 0.5 to 2; one beyond that the nearest of them, anything else 1, both with a problem. */
        private static double scale(JsonObject object, List<String> problems) {
            if (!object.has("scale")) {
                return 1;
            }
            double min = com.drehverschluss.hudscope.layout.Placement.MIN_SCALE;
            double max = com.drehverschluss.hudscope.layout.Placement.MAX_SCALE;
            JsonPrimitive p = primitive(object.get("scale"));
            double v = p != null && p.isNumber() ? p.getAsDouble() : Double.NaN;
            if (!Double.isFinite(v)) {
                problems.add("scale = " + object.get("scale") + " is not a number, using 1");
                return 1;
            }
            if (v < min || v > max) {
                double nearest = v < min ? min : max;
                problems.add("scale = " + object.get("scale") + " is not between " + min + " and " + max + ", using " + nearest);
                return nearest;
            }
            return v;
        }

        /** Only {@code true} counts; anything but true or false is removed with a problem. */
        private static boolean flag(JsonObject object, String key, List<String> problems) {
            if (!object.has(key)) {
                return false;
            }
            JsonPrimitive p = primitive(object.get(key));
            if (p == null || !p.isBoolean()) {
                problems.add(key + " = " + object.get(key) + " is not true or false, using false");
                return false;
            }
            return p.getAsBoolean();
        }

        /** A whole number from -1000 to 1000; one beyond that the nearest of them, anything else none (null), both with a problem. */
        private static Integer layer(JsonObject object, List<String> problems) {
            if (!object.has("layer")) {
                return null;
            }
            int limit = com.drehverschluss.hudscope.layout.HudLayers.LIMIT;
            JsonPrimitive p = primitive(object.get("layer"));
            if (p == null || !p.isNumber() || p.getAsDouble() != Math.rint(p.getAsDouble())) {
                problems.add("layer = " + object.get("layer") + " is not a whole number, layer removed");
                return null;
            }
            double v = p.getAsDouble();
            if (Math.abs(v) > limit) {
                int nearest = v > 0 ? limit : -limit;
                problems.add("layer = " + object.get("layer") + " is not between -" + limit + " and " + limit + ", using " + nearest);
                return nearest;
            }
            return (int) v;
        }

        /** A whole number of GUI pixels (at most 10000 either way); else 0 with a problem. */
        private static int whole(JsonObject object, String key, List<String> problems) {
            if (!object.has(key)) {
                return 0;
            }
            JsonPrimitive p = primitive(object.get(key));
            if (p == null || !p.isNumber()) {
                problems.add(key + " = " + object.get(key) + " is not a whole number, using 0");
                return 0;
            }
            double v = p.getAsDouble();
            if (v != Math.rint(v) || Math.abs(v) > 10000) {
                problems.add(key + " = " + object.get(key) + " is not a whole number of pixels (-10000 to 10000), using 0");
                return 0;
            }
            return (int) v;
        }

        @Override
        public String show(com.drehverschluss.hudscope.layout.Placement value) {
            return toJson(value).toString();
        }
    }

    /** What the player changed about the HUD layers of the game and other mods: layer id to {@link LayerPlacement}, only the changed ones. */
    public static final class LayerMap extends ConfigKey<Map<ResourceLocation, LayerPlacement>> {
        private static final List<String> KNOWN = List.of("anchor", "x", "y", "from", "scale", "hidden");

        public LayerMap(String section, String name, String... comment) {
            super(section, name, Map.of(), comment);
        }

        @Override
        public boolean sparse() {
            return true;
        }

        @Override
        public String defaultAndRange() {
            return "Default {} (every layer as its mod draws it).";
        }

        @Override
        public String show(Map<ResourceLocation, LayerPlacement> value) {
            return toJson(value).toString();
        }

        @Override
        public JsonElement toJson(Map<ResourceLocation, LayerPlacement> value) {
            JsonObject layers = new JsonObject();
            value.forEach((id, p) -> layers.add(id.toString(), layer(p)));
            return layers;
        }

        private static JsonObject layer(LayerPlacement p) {
            JsonObject object = new JsonObject();
            if (p.moved()) {
                object.addProperty("anchor", p.anchor().name());
                number(object, "x", p.x());
                number(object, "y", p.y());
                if (p.origin() != null) {
                    JsonObject from = new JsonObject();
                    LayerPlacement.Origin o = p.origin();
                    number(from, "x", o.shareX());
                    number(from, "dx", o.dx());
                    number(from, "y", o.shareY());
                    number(from, "dy", o.dy());
                    if (o.leftHeight() != null) {
                        from.addProperty("leftHeight", o.leftHeight());
                        from.addProperty("rightHeight", o.rightHeight());
                    }
                    object.add("from", from);
                }
                if (p.scale() != 1) {
                    number(object, "scale", Math.round(p.scale() * 1e6) / 1e6);
                }
            }
            if (p.hidden()) {
                object.addProperty("hidden", true);
            }
            return object;
        }

        /** Whole numbers without ".0". */
        private static void number(JsonObject object, String name, double value) {
            if (value == Math.rint(value)) {
                object.addProperty(name, (long) value);
            } else {
                object.addProperty(name, value);
            }
        }

        @Override
        public Checked<Map<ResourceLocation, LayerPlacement>> read(JsonElement element) {
            if (element == null || !element.isJsonObject()) {
                return wrongType(element, "a list of layers ({\"minecraft:title\": {\"anchor\": \"TOP_CENTER\", \"x\": 0, \"y\": 40}})");
            }
            Map<ResourceLocation, LayerPlacement> layers = new LinkedHashMap<>();
            List<String> problems = new ArrayList<>();
            element.getAsJsonObject().asMap().forEach((name, entry) -> {
                ResourceLocation id = ResourceLocation.tryParse(name.trim());
                if (id == null || !entry.isJsonObject()) {
                    problems.add(name + (id == null ? " is not a layer id (namespace:path)" : " is not a place ({ ... })") + ", removed");
                    return;
                }
                List<String> wrong = new ArrayList<>();
                LayerPlacement p = layer(entry.getAsJsonObject(), wrong);
                wrong.forEach(w -> problems.add(id + ": " + w));
                if (!p.isNone()) {
                    layers.put(id, p);
                }
            });
            Map<ResourceLocation, LayerPlacement> value = Collections.unmodifiableMap(layers);
            return problems.isEmpty() ? Checked.ok(value) : Checked.warn(value, dotted() + ": " + String.join("; ", problems));
        }

        private static LayerPlacement layer(JsonObject object, List<String> problems) {
            for (String key : object.keySet()) {
                if (!KNOWN.contains(key) && !key.equals(ConfigSpec.COMMENT)) {
                    problems.add("unknown entry \"" + key + "\" removed (known: " + String.join(", ", KNOWN) + ")");
                }
            }
            boolean hidden = PlacementKey.flag(object, "hidden", problems);
            HudAnchor anchor = null;
            if (object.has("anchor")) {
                JsonPrimitive p = primitive(object.get("anchor"));
                String text = p != null && p.isString() ? p.getAsString().trim().toUpperCase(java.util.Locale.ROOT) : "";
                anchor = Arrays.stream(HudAnchor.values()).filter(a -> a.name().equals(text)).findFirst().orElse(null);
                if (anchor == null) {
                    problems.add("anchor " + object.get("anchor") + " is none of " + Arrays.toString(HudAnchor.values()) + ", the layer stays where its mod draws it");
                }
            }
            if (anchor == null) {
                if (!object.has("anchor") && (object.has("x") || object.has("y") || object.has("scale"))) {
                    problems.add("x, y and scale need an anchor, removed");
                }
                return new LayerPlacement(null, 0, 0, 1, hidden, null);
            }
            double x = finite(object, "x", problems);
            double y = finite(object, "y", problems);
            LayerPlacement.Origin origin = null;
            if (object.has("from")) {
                if (object.get("from").isJsonObject()) {
                    JsonObject from = object.getAsJsonObject("from");
                    int before = problems.size();
                    double shareX = finite(from, "x", problems);
                    double shareY = finite(from, "y", problems);
                    double dx = finite(from, "dx", problems);
                    double dy = finite(from, "dy", problems);
                    boolean heights = from.has("leftHeight") && from.has("rightHeight");
                    int left = heights ? (int) finite(from, "leftHeight", problems) : 0;
                    int right = heights ? (int) finite(from, "rightHeight", problems) : 0;
                    if (problems.size() == before && shareX >= 0 && shareX <= 1 && shareY >= 0 && shareY <= 1) {
                        origin = new LayerPlacement.Origin(shareX, dx, shareY, dy, heights ? left : null, heights ? right : null);
                    }
                }
                if (origin == null) {
                    problems.add("from is not usable, it is measured again");
                }
            }
            return new LayerPlacement(anchor, x, y, PlacementKey.scale(object, problems), hidden, origin);
        }

        /** A number of pixels (at most 10000 either way); else 0 with a problem. */
        private static double finite(JsonObject object, String key, List<String> problems) {
            if (!object.has(key)) {
                return 0;
            }
            JsonPrimitive p = primitive(object.get(key));
            double v = p != null && p.isNumber() ? p.getAsDouble() : Double.NaN;
            if (!Double.isFinite(v) || Math.abs(v) > 10000) {
                problems.add(key + " = " + object.get(key) + " is not a number up to 10000, using 0");
                return 0;
            }
            return v;
        }
    }

    /**
     * The list of class resources. A wrong value in an entry only resets that value (warning); an entry without a valid effect id
     * or with an effect that is already in the list is removed (warning). Whether the effect exists is not checked here.
     */
    public static final class ResourceList extends ConfigKey<List<ClassResource>> {
        public static final int MAX_STACKS = 100;

        private static final String EFFECT = "effect";
        private static final String STACKS = "maxStacks";
        private static final String DURATION = "showDuration";
        private static final ClassResource FALLBACK = new ClassResource("minecraft:luck", 5, false);

        public ResourceList(String section, String name, List<ClassResource> defaultValue, String... comment) {
            super(section, name, List.copyOf(defaultValue), comment);
        }

        @Override
        public String defaultAndRange() {
            return "Delete the file to get the default list back.";
        }

        @Override
        public JsonElement toJson(List<ClassResource> value) {
            JsonArray array = new JsonArray();
            for (ClassResource entry : value) {
                JsonObject object = new JsonObject();
                object.addProperty(EFFECT, entry.effect().toString());
                object.addProperty(STACKS, entry.maxStacks());
                object.addProperty(DURATION, entry.showDuration());
                array.add(object);
            }
            return array;
        }

        @Override
        public Checked<List<ClassResource>> read(JsonElement element) {
            if (element == null || !element.isJsonArray()) {
                return wrongType(element, "a list of entries ([{ \"effect\": ... }, ...])");
            }
            Map<ResourceLocation, ClassResource> entries = new LinkedHashMap<>();
            List<String> problems = new ArrayList<>();
            for (JsonElement entry : element.getAsJsonArray()) {
                JsonObject object = entry.isJsonObject() ? entry.getAsJsonObject() : new JsonObject();
                JsonPrimitive id = primitive(object.get(EFFECT));
                ResourceLocation effect = id != null && id.isString() ? ResourceLocation.tryParse(id.getAsString().trim()) : null;
                if (effect == null) {
                    problems.add("removed " + entry + " (no valid effect id)");
                } else if (entries.containsKey(effect)) {
                    problems.add("removed the second entry for " + effect);
                } else {
                    entries.put(effect, entry(effect, object, problems));
                }
            }
            List<ClassResource> value = List.copyOf(entries.values());
            return problems.isEmpty() ? Checked.ok(value) : Checked.warn(value, dotted() + ": " + String.join(", ", problems));
        }

        /** Missing values are the ones of the default entry for this effect, or plain ones. */
        private ClassResource entry(ResourceLocation effect, JsonObject object, List<String> problems) {
            ClassResource standard = defaultValue().stream().filter(e -> e.effect().equals(effect)).findFirst().orElse(FALLBACK);
            for (String name : object.keySet()) {
                if (!List.of(EFFECT, STACKS, DURATION).contains(name)) {
                    problems.add(effect + ": removed unknown key " + name);
                }
            }
            int stacks = standard.maxStacks();
            if (object.has(STACKS)) {
                Checked<Integer> checked = new Int(section(), effect + " " + STACKS, stacks, 1, MAX_STACKS).read(object.get(STACKS));
                stacks = checked.value();
                if (checked.message() != null) {
                    problems.add(checked.message());
                }
            }
            boolean duration = standard.showDuration();
            if (object.has(DURATION)) {
                Checked<Boolean> checked = new Bool(section(), effect + " " + DURATION, duration).read(object.get(DURATION));
                duration = checked.value();
                if (checked.message() != null) {
                    problems.add(checked.message());
                }
            }
            return new ClassResource(effect, stacks, duration);
        }

        @Override
        public String show(List<ClassResource> value) {
            return String.valueOf(value);
        }
    }

    /**
     * The places of spells, a list whose later entries go first ({@link com.drehverschluss.hudscope.skill.SkillAssignment}). An entry that
     * cannot be used is removed, of two entries for one spell the later one stays (warning). Whether the spell exists is not checked here.
     */
    public static final class SpellPlaces extends ConfigKey<Map<SpellKey, Place>> {
        private static final String MOD = "mod";
        private static final String SPELL = "spell";
        private static final String BAR = "bar";
        private static final String SLOT = "slot";
        private static final String HIDDEN = "hidden";
        private static final String CONTROL = "control";
        private static final String ITEM = "item";

        public SpellPlaces(String section, String name, String... comment) {
            super(section, name, Map.of(), comment);
        }

        @Override
        public String defaultAndRange() {
            return "Default: no entries. Example: [{\"mod\": \"spell_engine\", \"spell\": \"wizards:fireball\", \"bar\": 1, \"slot\": 3}, "
                    + "{\"control\": \"key.inventory\", \"bar\": 2, \"slot\": 1, \"item\": \"minecraft:chest\"}].";
        }

        @Override
        public JsonElement toJson(Map<SpellKey, Place> value) {
            JsonArray array = new JsonArray();
            value.forEach((key, place) -> {
                JsonObject object = new JsonObject();
                if (key.isControl()) {
                    object.addProperty(CONTROL, key.controlName());
                } else {
                    writeSpell(object, key);
                }
                if (place.hidden()) {
                    object.addProperty(HIDDEN, true);
                } else {
                    object.addProperty(BAR, place.bar());
                    object.addProperty(SLOT, place.slot());
                    if (!place.item().isEmpty()) {
                        object.addProperty(ITEM, place.item());
                    }
                }
                array.add(object);
            });
            return array;
        }

        @Override
        public Checked<Map<SpellKey, Place>> read(JsonElement element) {
            if (element == null || !element.isJsonArray()) {
                return wrongType(element, "a list of entries ([{ \"mod\": ..., \"spell\": ... }, ...])");
            }
            Map<SpellKey, Place> entries = new LinkedHashMap<>();
            List<String> problems = new ArrayList<>();
            for (JsonElement entry : element.getAsJsonArray()) {
                JsonObject object = entry.isJsonObject() ? entry.getAsJsonObject() : new JsonObject();
                SpellKey key = object.has(CONTROL) ? control(object) : spell(object);
                Place place = place(object, key != null && key.isControl(), problems);
                if (key == null) {
                    problems.add("removed " + entry + " (needs mod and spell, or control)");
                } else if (place == null) {
                    problems.add("removed " + entry + " (needs bar 1 to " + SkillAssignment.BARS + " and slot 1 to " + SkillAssignment.SLOTS + ", or hidden: true)");
                } else {
                    if (entries.remove(key) != null) {
                        problems.add("removed the first entry for " + key);
                    }
                    entries.put(key, place);
                }
            }
            Map<SpellKey, Place> value = Collections.unmodifiableMap(entries);
            return problems.isEmpty() ? Checked.ok(value) : Checked.warn(value, dotted() + ": " + String.join(", ", problems));
        }

        private static SpellKey control(JsonObject object) {
            JsonPrimitive name = primitive(object.get(CONTROL));
            return name != null && name.isString() && !name.getAsString().isBlank() ? SpellKey.control(name.getAsString().trim()) : null;
        }

        /** The spell of an entry; null: none, or not a valid one. */
        static SpellKey spell(JsonObject object) {
            JsonPrimitive mod = primitive(object.get(MOD));
            JsonPrimitive id = primitive(object.get(SPELL));
            ResourceLocation spell = id != null && id.isString() ? ResourceLocation.tryParse(id.getAsString().trim()) : null;
            boolean valid = mod != null && mod.isString() && !mod.getAsString().isBlank() && !mod.getAsString().trim().equals(SpellKey.CONTROLS) && spell != null;
            return valid ? new SpellKey(mod.getAsString().trim(), spell) : null;
        }

        static void writeSpell(JsonObject object, SpellKey key) {
            object.addProperty(MOD, key.mod());
            object.addProperty(SPELL, key.spell().toString());
        }

        /** Null: neither hidden nor a place that exists. */
        private static Place place(JsonObject object, boolean control, List<String> problems) {
            JsonPrimitive hidden = primitive(object.get(HIDDEN));
            if (!control && hidden != null && hidden.isBoolean() && hidden.getAsBoolean()) {
                return Place.HIDDEN;
            }
            String item = "";
            if (control && object.has(ITEM)) {
                JsonPrimitive p = primitive(object.get(ITEM));
                ResourceLocation id = p != null && p.isString() ? ResourceLocation.tryParse(p.getAsString().trim()) : null;
                if (id == null) {
                    problems.add("item = " + object.get(ITEM) + " is not a valid id (namespace:path), removed");
                } else {
                    item = id.toString();
                }
            }
            int bar = number(object.get(BAR), SkillAssignment.BARS);
            int slot = number(object.get(SLOT), SkillAssignment.SLOTS);
            return bar > 0 && slot > 0 ? new Place(bar, slot, item) : null;
        }

        /** A whole number from 1 to {@code max}, else 0. */
        private static int number(JsonElement element, int max) {
            JsonPrimitive p = primitive(element);
            double v = p != null && p.isNumber() ? p.getAsDouble() : 0;
            return v == Math.rint(v) && v >= 1 && v <= max ? (int) v : 0;
        }

        @Override
        public String show(Map<SpellKey, Place> value) {
            return value.isEmpty() ? "no places" : String.join(", ", value.entrySet().stream()
                    .map(e -> e.getKey() + (e.getValue().hidden() ? " hidden" : " bar " + e.getValue().bar() + " slot " + e.getValue().slot())).toList());
        }
    }

    /** The keys of single spells ({@code skills.keys}); a wrong entry is removed with a warning, spells and keys that do not exist are kept. */
    public static final class SpellBindings extends ConfigKey<Map<SpellKey, SpellBinding>> {
        private static final String KEY = "key";
        private static final String MODIFIER = "modifier";
        private static final List<String> MODIFIERS = List.of("SHIFT", "CONTROL", "ALT");

        public SpellBindings(String section, String name, String... comment) {
            super(section, name, Map.of(), comment);
        }

        @Override
        public String defaultAndRange() {
            return "Default: no entries. Example: [{\"mod\": \"irons_spellbooks\", \"spell\": \"irons_spellbooks:heal\", \"key\": \"key.keyboard.h\", \"modifier\": \"SHIFT\"}].";
        }

        @Override
        public JsonElement toJson(Map<SpellKey, SpellBinding> value) {
            JsonArray array = new JsonArray();
            value.forEach((spell, binding) -> {
                JsonObject object = new JsonObject();
                SpellPlaces.writeSpell(object, spell);
                object.addProperty(KEY, binding.key());
                if (!binding.modifier().isEmpty()) {
                    object.addProperty(MODIFIER, binding.modifier());
                }
                array.add(object);
            });
            return array;
        }

        @Override
        public Checked<Map<SpellKey, SpellBinding>> read(JsonElement element) {
            if (element == null || !element.isJsonArray()) {
                return wrongType(element, "a list of entries ([{ \"mod\": ..., \"spell\": ..., \"key\": ... }, ...])");
            }
            Map<SpellKey, SpellBinding> entries = new LinkedHashMap<>();
            List<String> problems = new ArrayList<>();
            for (JsonElement entry : element.getAsJsonArray()) {
                JsonObject object = entry.isJsonObject() ? entry.getAsJsonObject() : new JsonObject();
                SpellKey spell = SpellPlaces.spell(object);
                JsonPrimitive key = primitive(object.get(KEY));
                String name = key != null && key.isString() ? key.getAsString().trim() : "";
                JsonPrimitive m = primitive(object.get(MODIFIER));
                String modifier = m != null && m.isString() ? m.getAsString().trim().toUpperCase(java.util.Locale.ROOT) : "";
                if (spell == null || !name.startsWith("key.keyboard.") && !name.startsWith("key.mouse.")) {
                    problems.add("removed " + entry + " (needs mod, spell and a key like \"key.keyboard.r\" or \"key.mouse.4\")");
                } else if (object.has(MODIFIER) && !modifier.isEmpty() && !MODIFIERS.contains(modifier)) {
                    problems.add("removed " + entry + " (modifier is none of " + MODIFIERS + ")");
                } else {
                    entries.put(spell, new SpellBinding(name, modifier));
                }
            }
            Map<SpellKey, SpellBinding> value = Collections.unmodifiableMap(entries);
            return problems.isEmpty() ? Checked.ok(value) : Checked.warn(value, dotted() + ": " + String.join(", ", problems));
        }

        @Override
        public String show(Map<SpellKey, SpellBinding> value) {
            return value.isEmpty() ? "no keys" : String.join(", ", value.entrySet().stream().map(e -> e.getKey() + " = " + e.getValue()).toList());
        }
    }

    /** A list of spells; a wrong entry is removed with a warning. */
    public static final class SpellList extends ConfigKey<Set<SpellKey>> {
        public SpellList(String section, String name, String... comment) {
            super(section, name, Set.of(), comment);
        }

        @Override
        public String defaultAndRange() {
            return "Default: no entries. Example: [{\"mod\": \"irons_spellbooks\", \"spell\": \"irons_spellbooks:fire_breath\"}].";
        }

        @Override
        public JsonElement toJson(Set<SpellKey> value) {
            JsonArray array = new JsonArray();
            for (SpellKey spell : value) {
                JsonObject object = new JsonObject();
                SpellPlaces.writeSpell(object, spell);
                array.add(object);
            }
            return array;
        }

        @Override
        public Checked<Set<SpellKey>> read(JsonElement element) {
            if (element == null || !element.isJsonArray()) {
                return wrongType(element, "a list of entries ([{ \"mod\": ..., \"spell\": ... }, ...])");
            }
            Set<SpellKey> spells = new LinkedHashSet<>();
            List<String> problems = new ArrayList<>();
            for (JsonElement entry : element.getAsJsonArray()) {
                SpellKey spell = entry.isJsonObject() ? SpellPlaces.spell(entry.getAsJsonObject()) : null;
                if (spell == null) {
                    problems.add("removed " + entry + " (needs mod and spell)");
                } else {
                    spells.add(spell);
                }
            }
            Set<SpellKey> value = Collections.unmodifiableSet(spells);
            return problems.isEmpty() ? Checked.ok(value) : Checked.warn(value, dotted() + ": " + String.join(", ", problems));
        }

        @Override
        public String show(Set<SpellKey> value) {
            return value.isEmpty() ? "none" : String.join(", ", value.stream().map(SpellKey::toString).toList());
        }
    }
}
