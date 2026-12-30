package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.platform.Services;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Names for the HUD layers instead of their ids. A translation {@code hudscope.layer.<namespace>.<path>} counts (Hudscope has the ones of the
 * game, a resource pack can add others), else the id is made readable: {@code loot_journal:pickup_overlay} becomes "Pickup" of the mod
 * "Loot Journal".
 */
public final class LayerNames {
    /** Say nothing about what is shown. */
    private static final Set<String> EMPTY_WORDS = Set.of("overlay", "hud", "gui", "layer", "ui", "render", "renderer", "display");

    private LayerNames() {}

    /** The name of the mod as its own information gives it. */
    public static String mod(ResourceLocation id) {
        return Services.PLATFORM.getModName(id.getNamespace());
    }

    /** What the layer shows; the name of the mod if the id says nothing else. */
    public static Component name(ResourceLocation id) {
        String key = "hudscope.layer." + id.getNamespace() + "." + id.getPath().replace('/', '.');
        if (Language.getInstance().has(key)) {
            return Component.translatable(key);
        }
        String words = words(id);
        // "Natures Compass" of the mod "Nature's Compass"
        return Component.literal(words.isEmpty() || plain(words).equals(plain(mod(id))) ? mod(id) : words);
    }

    /** With the name of the mod in front, except for the game itself and where it would say the same twice. */
    public static Component full(ResourceLocation id) {
        Component name = name(id);
        // "Flaskborne" is enough of "Flaskborne - RPG Potions"
        String mod = mod(id).split(" - |: ")[0].trim();
        if (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || plain(name.getString()).contains(plain(mod))) {
            return name;
        }
        // "Party" of the mod "Better Party"
        return plain(mod).contains(plain(name.getString())) ? Component.literal(mod) : Component.literal(mod + ": ").append(name);
    }

    private static String plain(String text) {
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    /** Some mods put the first letters of their name in front, "ia" for Immersive Aircraft. */
    private static boolean initials(String word, ResourceLocation id) {
        return word.length() > 1 && (first(mod(id)).startsWith(word) || first(id.getNamespace()).startsWith(word));
    }

    private static String first(String name) {
        StringBuilder letters = new StringBuilder();
        for (String word : name.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (!word.isEmpty()) {
                letters.append(word.charAt(0));
            }
        }
        return letters.toString();
    }

    private static String words(ResourceLocation id) {
        List<String> words = new ArrayList<>();
        for (String word : id.getPath().split("[^a-z0-9]+")) {
            if (!word.isEmpty() && !EMPTY_WORDS.contains(word) && !initials(word, id)) {
                words.add(Character.toUpperCase(word.charAt(0)) + word.substring(1));
            }
        }
        return String.join(" ", words);
    }
}
