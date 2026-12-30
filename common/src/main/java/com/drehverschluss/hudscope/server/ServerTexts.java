package com.drehverschluss.hudscope.server;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudArea;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Texts of the server: every player reads them in the own language, the console and players without Hudscope in English (from the language
 * file in the jar, a dedicated server does not load it).
 */
final class ServerTexts {
    private static final String PREFIX = "message.hudscope.server.";
    private static final JsonObject ENGLISH = english();

    private ServerTexts() {}

    static MutableComponent of(String key, Object... args) {
        String full = PREFIX + key;
        return Component.translatableWithFallback(full, ENGLISH.has(full) ? ENGLISH.get(full).getAsString() : full, args);
    }

    static Component area(HudArea area) {
        return of("area." + area.key());
    }

    /** "Layout, Theme". */
    static Component areas(Collection<HudArea> areas) {
        MutableComponent text = Component.empty();
        boolean first = true;
        for (HudArea area : areas) {
            text.append(first ? "" : ", ").append(area(area));
            first = false;
        }
        return text;
    }

    private static JsonObject english() {
        try (Reader reader = new InputStreamReader(ServerTexts.class.getResourceAsStream("/assets/" + Constants.MOD_ID + "/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            return new Gson().fromJson(reader, JsonObject.class);
        } catch (Exception e) {
            Constants.LOG.warn("Hudscope: no English texts for the server", e);
            return new JsonObject();
        }
    }
}
