package com.drehverschluss.hudscope.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One config file ({@code config/hudscope/<fileName>.json}): its comment, its sections in file order and the keys of
 * every section in file order.
 *
 * @param fileName    file name without {@code .json}
 * @param fileComment lines of the {@code _comment} at the top of the file
 * @param sections    sections in file order
 * @param keys        all keys; their order in this list is the order inside a section
 */
public record ConfigSpec(String fileName, List<String> fileComment, List<Section> sections, List<ConfigKey<?>> keys) {
    /** Name of the comment entries, at the top of the file and in every section. */
    public static final String COMMENT = "_comment";

    /**
     * One section of the file.
     *
     * @param name    section name (JSON object at the top level)
     * @param comment comment lines of the section itself; the lines of its keys follow in the file
     */
    public record Section(String name, List<String> comment) {
        public Section(String name, String... comment) {
            this(name, List.of(comment));
        }
    }

    public ConfigSpec {
        fileComment = List.copyOf(fileComment);
        sections = List.copyOf(sections);
        keys = List.copyOf(keys);
        Set<String> sectionNames = new HashSet<>();
        for (Section section : sections) {
            if (!sectionNames.add(section.name())) {
                throw new IllegalStateException("Hudscope config " + fileName + ": section " + section.name() + " twice");
            }
        }
        Set<String> paths = new HashSet<>();
        for (ConfigKey<?> key : keys) {
            if (!sectionNames.contains(key.section())) {
                throw new IllegalStateException("Hudscope config " + fileName + ": key " + key + " has no section");
            }
            if (key.name().equals(COMMENT) || !paths.add(key.dotted())) {
                throw new IllegalStateException("Hudscope config " + fileName + ": key " + key + " defined twice");
            }
        }
    }

    /** The keys of one section, in file order. */
    public List<ConfigKey<?>> keysOf(String section) {
        List<ConfigKey<?>> result = new ArrayList<>();
        for (ConfigKey<?> key : keys) {
            if (key.section().equals(section)) {
                result.add(key);
            }
        }
        return result;
    }

    /** {@code config/hudscope/<fileName>.json}, for messages. */
    public String displayPath() {
        return "config/hudscope/" + fileName + ".json";
    }
}
