package com.drehverschluss.hudscope.config;

import java.util.List;

/** All config files of Hudscope, read together (client start, resource reload with F3+T, {@code /hudscope reload}). */
public final class HudscopeConfigs {
    private HudscopeConfigs() {}

    /** What happened to one file, for the message of the command. */
    public record Loaded(ConfigSpec spec, JsonConfigFile.Result result) {}

    public static List<Loaded> load() {
        return List.of(new Loaded(HudscopeConfig.SPEC, HudscopeConfig.load()), new Loaded(ClassResourcesConfig.SPEC, ClassResourcesConfig.load()),
                new Loaded(SkillsConfig.SPEC, SkillsConfig.load()));
    }
}
