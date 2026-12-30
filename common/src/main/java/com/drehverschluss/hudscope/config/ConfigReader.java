package com.drehverschluss.hudscope.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Checks the content of a config file key by key and builds the file as it is written. One wrong value only resets
 * that value, not the whole file. The rules (also in the {@code _comment} at the top of the file):
 * <ul>
 *     <li>out of range: the nearest allowed value (warning)</li>
 *     <li>unknown choice, wrong type, invalid id: the default or the entry is removed (warning)</li>
 *     <li>choice in another case, id without namespace: the right spelling (info)</li>
 *     <li>missing key or section: the default (info)</li>
 *     <li>unknown key or section: removed (warning)</li>
 *     <li>{@code _comment}: ignored, written anew</li>
 * </ul>
 * A warning means a value of the user was lost or changed; the caller then keeps the old file as a backup.
 */
public final class ConfigReader {
    private ConfigReader() {}

    /**
     * @param values   the values to use
     * @param json     the file as it is written
     * @param infos    log lines (info)
     * @param warnings log lines (warning); not empty: values of the user were lost or changed
     */
    public record Result(ConfigValues values, JsonObject json, List<String> infos, List<String> warnings) {}

    /**
     * @param raw   content of the file (not changed)
     * @param fresh true: there was no file, so missing keys are not reported one by one
     */
    public static Result read(ConfigSpec spec, JsonObject raw, boolean fresh) {
        List<String> infos = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Map<ConfigKey<?>, Object> values = new IdentityHashMap<>();

        for (Map.Entry<String, JsonElement> entry : raw.entrySet()) {
            String name = entry.getKey();
            if (!name.equals(ConfigSpec.COMMENT) && spec.sections().stream().noneMatch(s -> s.name().equals(name))) {
                warnings.add("unknown section " + name + ", removed");
            }
        }

        for (ConfigSpec.Section section : spec.sections()) {
            JsonElement element = raw.get(section.name());
            JsonObject object;
            if (element == null) {
                if (!fresh) {
                    infos.add("added missing section " + section.name() + " with its defaults");
                }
                object = new JsonObject();
            } else if (!element.isJsonObject()) {
                warnings.add(section.name() + " is not a section ({ ... }), using its defaults");
                object = new JsonObject();
            } else {
                object = element.getAsJsonObject();
                List<ConfigKey<?>> keys = spec.keysOf(section.name());
                for (String name : object.keySet()) {
                    if (!name.equals(ConfigSpec.COMMENT) && keys.stream().noneMatch(k -> k.name().equals(name))) {
                        warnings.add("unknown key " + section.name() + "." + name + ", removed");
                    }
                }
            }
            for (ConfigKey<?> key : spec.keysOf(section.name())) {
                JsonElement value = object.get(key.name());
                if (value == null) {
                    if (element != null && element.isJsonObject() && !fresh && !key.sparse()) {
                        infos.add("added missing key " + key.dotted() + " = " + showDefault(key));
                    }
                    values.put(key, key.defaultValue());
                    continue;
                }
                ConfigKey.Checked<?> checked = key.read(value);
                values.put(key, checked.value());
                if (checked.message() != null) {
                    (checked.warning() ? warnings : infos).add(checked.message());
                }
            }
        }
        ConfigValues result = new ConfigValues(spec, values);
        return new Result(result, toJson(result), infos, warnings);
    }

    /** The file content (with the {@code _comment} entries) for these values. */
    public static JsonObject toJson(ConfigValues values) {
        ConfigSpec spec = values.spec();
        JsonObject root = new JsonObject();
        root.add(ConfigSpec.COMMENT, lines(spec.fileComment()));
        for (ConfigSpec.Section section : spec.sections()) {
            JsonObject object = new JsonObject();
            List<ConfigKey<?>> keys = spec.keysOf(section.name());
            List<String> comment = new ArrayList<>(section.comment());
            for (ConfigKey<?> key : keys) {
                comment.addAll(keyComment(key));
            }
            object.add(ConfigSpec.COMMENT, lines(comment));
            for (ConfigKey<?> key : keys) {
                if (key.sparse() && java.util.Objects.equals(values.get(key), key.defaultValue())) {
                    continue;
                }
                object.add(key.name(), json(key, values));
            }
            root.add(section.name(), object);
        }
        return root;
    }

    /** Only these settings, without comments; what is missing is at its default. */
    static JsonObject plain(ConfigValues values, List<ConfigKey<?>> keys) {
        JsonObject root = new JsonObject();
        for (ConfigKey<?> key : keys) {
            if (key.sparse() && java.util.Objects.equals(values.get(key), key.defaultValue())) {
                continue;
            }
            if (!root.has(key.section())) {
                root.add(key.section(), new JsonObject());
            }
            root.getAsJsonObject(key.section()).add(key.name(), json(key, values));
        }
        return root;
    }

    /** Longest comment line that gets default and range appended (else they get a line of their own). */
    private static final int MAX_LINE = 120;

    /**
     * The comment lines of one key: {@code name: } before the first line, two spaces before the others. Default and
     * range follow at the end of the last line if it ends a sentence and stays short enough, else on a line of their
     * own.
     */
    static List<String> keyComment(ConfigKey<?> key) {
        List<String> lines = new ArrayList<>();
        List<String> comment = key.comment();
        for (int i = 0; i < comment.size(); i++) {
            lines.add((i == 0 ? key.name() + ": " : "  ") + comment.get(i));
        }
        String last = lines.get(lines.size() - 1);
        String range = key.defaultAndRange();
        if (last.endsWith(".") && last.length() + 1 + range.length() <= MAX_LINE) {
            lines.set(lines.size() - 1, last + " " + range);
        } else {
            lines.add("  " + range);
        }
        return lines;
    }

    private static JsonArray lines(List<String> lines) {
        JsonArray array = new JsonArray();
        lines.forEach(array::add);
        return array;
    }

    private static <T> JsonElement json(ConfigKey<T> key, ConfigValues values) {
        return key.toJson(values.get(key));
    }

    private static <T> String showDefault(ConfigKey<T> key) {
        return key.show(key.defaultValue());
    }
}
