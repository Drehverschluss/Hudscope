package com.drehverschluss.hudscope.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** All values of one config file at one moment. Never changed after it is built; a new load makes a new object. */
public final class ConfigValues {
    private final ConfigSpec spec;
    private final Map<ConfigKey<?>, Object> values;

    ConfigValues(ConfigSpec spec, Map<ConfigKey<?>, Object> values) {
        this.spec = spec;
        Map<ConfigKey<?>, Object> copy = new IdentityHashMap<>();
        for (ConfigKey<?> key : spec.keys()) {
            Object value = values.get(key);
            copy.put(key, value != null ? value : key.defaultValue());
        }
        this.values = Collections.unmodifiableMap(copy);
    }

    public static ConfigValues defaults(ConfigSpec spec) {
        return new ConfigValues(spec, Map.of());
    }

    /** A copy with another value for one key. */
    public <T> ConfigValues with(ConfigKey<T> key, T value) {
        Map<ConfigKey<?>, Object> changed = new IdentityHashMap<>(values);
        changed.put(key, value);
        return new ConfigValues(spec, changed);
    }

    /** A copy with these settings from another one (which may belong to another file that has them too). */
    public ConfigValues take(ConfigValues from, List<ConfigKey<?>> keys) {
        Map<ConfigKey<?>, Object> changed = new IdentityHashMap<>(values);
        for (ConfigKey<?> key : keys) {
            changed.put(key, from.get(key));
        }
        return new ConfigValues(spec, changed);
    }

    public ConfigSpec spec() {
        return spec;
    }

    @SuppressWarnings("unchecked")
    public <T> T get(ConfigKey<T> key) {
        T value = (T) values.get(key);
        if (value == null) {
            throw new IllegalArgumentException("Hudscope config: no entry for " + key + " in " + spec.fileName());
        }
        return value;
    }

    /** {@code section.name old -> new} for every key whose value differs, in file order. */
    public List<String> changesFrom(ConfigValues before) {
        List<String> changes = new ArrayList<>();
        for (ConfigKey<?> key : spec.keys()) {
            Object old = before.values.get(key);
            Object now = values.get(key);
            if (!Objects.equals(old, now)) {
                changes.add(key.dotted() + " " + show(key, old) + " -> " + show(key, now));
            }
        }
        return changes;
    }

    @SuppressWarnings("unchecked")
    private static <T> String show(ConfigKey<T> key, Object value) {
        return key.show((T) value);
    }
}
