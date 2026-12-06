package com.drehverschluss.hudscope.platform.services;

import java.nio.file.Path;

/** Facts about the loader and the installed mods. */
public interface IPlatformHelper {
    /** "NeoForge" or "Fabric". */
    String getPlatformName();

    /** Is a mod with this id installed (valid once mod loading has started). */
    boolean isModLoaded(String modId);

    /** The mod is installed in this version or a newer one. */
    boolean isModAtLeast(String modId, String version);

    /** The config folder of the game ({@code config/}); Hudscope keeps its files in {@code config/hudscope/}. */
    Path getConfigDir();

    /** Running in a development environment (Gradle run). */
    boolean isDevelopmentEnvironment();

    /** "development" or "production". */
    default String getEnvironmentName() {
        return isDevelopmentEnvironment() ? "development" : "production";
    }
}
