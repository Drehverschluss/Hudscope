package com.drehverschluss.hudscope.compat.controls;

import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.input.HeldSpell;
import com.drehverschluss.hudscope.input.KeyStates;
import com.drehverschluss.hudscope.input.SkillKeys;
import com.drehverschluss.hudscope.skill.Place;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import com.drehverschluss.hudscope.state.HudState.Skills.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Everything in the controls screen of the game (without the keys of Hudscope for the slots and the next bar) as something a slot can do: opening a backpack, switching a
 * jetpack on ... Only what the player put into a slot is there ({@link SkillsConfig}), it never fills a slot by itself.
 * <p>
 * A slot presses the key mapping itself and counts the press, so it works without a key as well. What does not notice: mods that look at the
 * keyboard instead of the mapping, and mappings with a modifier where the mod asks whether the key is held. Whether a function is switched on,
 * and whether it has a cooldown, is not known here.
 */
public final class ControlSource {
    /** A function without the key, which can change at any time. */
    private record Entry(SpellKey id, KeyMapping mapping, ItemStack item, String sign) {}

    private List<Entry> entries = List.of();
    private Map<SpellKey, Place> seenPlaces;
    private String seenLanguage = "";

    /** The functions the player gave a slot, as far as there is such a mapping. */
    public List<Slot> read() {
        Map<SpellKey, Place> places = SkillsConfig.places();
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (places != seenPlaces || !language.equals(seenLanguage)) {
            seenPlaces = places;
            seenLanguage = language;
            entries = entries(places);
        }
        if (entries.isEmpty()) {
            return List.of();
        }
        List<Slot> slots = new ArrayList<>(entries.size());
        for (Entry e : entries) {
            slots.add(slot(e));
        }
        return slots;
    }

    private static List<Entry> entries(Map<SpellKey, Place> places) {
        List<Entry> next = new ArrayList<>();
        places.forEach((id, place) -> {
            KeyMapping mapping = mapping(id);
            if (mapping != null) {
                next.add(entry(id, mapping, place.item()));
            }
        });
        return List.copyOf(next);
    }

    /** By its name; null: there is none, or it is a key for a slot, which would press itself. */
    private static KeyMapping mapping(String name) {
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.getName().equals(name)) {
                return SkillKeys.isOwn(mapping) ? null : mapping;
            }
        }
        return null;
    }

    /** The mapping of a function; null: there is none (any more). */
    public static KeyMapping mapping(SpellKey id) {
        return id.isControl() ? mapping(id.controlName()) : null;
    }

    /** All functions that can have a slot, in the order of the controls screen: by category, then by name. */
    public static List<KeyMapping> all() {
        return Arrays.stream(Minecraft.getInstance().options.keyMappings).filter(mapping -> !SkillKeys.isOwn(mapping)).sorted().toList();
    }

    /** A function as it looks in a slot, also if it has none. */
    public static Slot slot(KeyMapping mapping) {
        SpellKey id = SpellKey.control(mapping.getName());
        Place place = SkillsConfig.places().get(id);
        return slot(entry(id, mapping, place != null ? place.item() : ""));
    }

    private static Slot slot(Entry e) {
        return new Slot(e.id.mod(), e.id.spell(), null, KeyLabels.of(e.mapping), Origin.UNKNOWN, 0f, 0, 0, false, false, false, e.item, e.sign);
    }

    private static Entry entry(SpellKey id, KeyMapping mapping, String item) {
        ItemStack stack = item(item);
        return new Entry(id, mapping, stack, stack.isEmpty() ? sign(I18n.get(mapping.getName())) : "");
    }

    private static ItemStack item(String id) {
        ResourceLocation location = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        return location == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(location).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    /** The first letters of up to three words, or of the only word. */
    static String sign(String name) {
        StringBuilder initials = new StringBuilder();
        StringBuilder letters = new StringBuilder();
        boolean start = true;
        for (char c : name.toUpperCase(Locale.ROOT).toCharArray()) {
            if (!Character.isLetterOrDigit(c)) {
                start = true;
                continue;
            }
            if (PixelFont.has(c)) {
                letters.append(c);
                if (start) {
                    initials.append(c);
                }
            }
            start = false;
        }
        String sign = initials.length() > 1 ? initials.toString() : letters.toString();
        return sign.isEmpty() ? "?" : sign.substring(0, Math.min(KeyLabels.MAX, sign.length()));
    }

    /** Name of a function; null: there is none (any more). */
    public static Component name(SpellKey id) {
        KeyMapping mapping = mapping(id);
        return mapping != null ? Component.translatable(mapping.getName()) : null;
    }

    /** Null: there is no such function (any more). */
    public HeldSpell press(SpellKey id) {
        for (Entry e : entries) {
            if (e.id.equals(id)) {
                return new Press(e.mapping);
            }
        }
        return null;
    }

    private static final class Press implements HeldSpell {
        private final KeyMapping mapping;
        private boolean pressed;

        private Press(KeyMapping mapping) {
            this.mapping = mapping;
        }

        @Override
        public boolean tick() {
            // only once: a mapping that toggles (sneaking, sprinting) would switch back again
            if (!pressed) {
                pressed = true;
                KeyStates.click(mapping);
                mapping.setDown(true);
            }
            return true;
        }

        @Override
        public void stop() {
            if (pressed) {
                KeyStates.release(mapping);
            }
        }
    }
}
