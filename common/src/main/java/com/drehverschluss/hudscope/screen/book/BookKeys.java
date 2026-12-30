package com.drehverschluss.hudscope.screen.book;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.input.KeyOverlaps;
import com.drehverschluss.hudscope.input.SkillKeys;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/**
 * The keys in the skill book. The ones of the slots and of the next bar are the same as in the controls of the game and are written to the
 * {@code options.txt} when the book closes; the ones of single spells are in {@link SkillsConfig#keys()}. Keys of other mods are only read.
 */
final class BookKeys {
    /** The keys of the controls when the book was opened. */
    private final List<SpellBinding> before = current();
    /** What else each key does, see {@link #refresh}. */
    private Map<KeyMapping, KeyOverlaps> overlaps = Map.of();

    private static List<SpellBinding> current() {
        List<SpellBinding> keys = new ArrayList<>();
        SkillKeys.mappings().forEach(mapping -> keys.add(ClientServices.HUD.bound(mapping)));
        return keys;
    }

    /** The key for a slot, counted over all bars: while the bars share their keys the one of the same slot of bar 1. */
    static KeyMapping ofSlot(int slot) {
        int bar = HudscopeConfig.sharedKeys() ? 0 : slot / SkillAssignment.SLOTS;
        return SkillKeys.slotKey(bar, slot % SkillAssignment.SLOTS);
    }

    /** Looks again what the keys do besides. */
    void refresh(Collection<SpellKey> spells) {
        Map<KeyMapping, KeyOverlaps> next = new HashMap<>();
        for (int slot = 0; slot < SkillAssignment.BARS * SkillAssignment.SLOTS; slot++) {
            next.computeIfAbsent(ofSlot(slot), key -> KeyOverlaps.of(key, spells));
        }
        if (HudscopeConfig.sharedKeys()) {
            next.put(SkillKeys.NEXT_BAR, KeyOverlaps.of(SkillKeys.NEXT_BAR, spells));
        }
        for (SpellKey spell : spells) {
            KeyMapping key = SkillKeys.spellKey(spell);
            if (key != null) {
                next.computeIfAbsent(key, k -> KeyOverlaps.of(k, spells));
            }
        }
        overlaps = next;
    }

    KeyOverlaps overlaps(KeyMapping key) {
        return overlaps.getOrDefault(key, KeyOverlaps.NONE);
    }

    /** The modifier that is held; empty: none. NeoForge knows one per key. */
    static String modifier() {
        return Screen.hasShiftDown() ? "SHIFT" : Screen.hasControlDown() ? "CONTROL" : Screen.hasAltDown() ? "ALT" : "";
    }

    /** A key that only goes together with another one here. */
    static boolean isModifier(int key) {
        return key >= GLFW.GLFW_KEY_LEFT_SHIFT && key <= GLFW.GLFW_KEY_RIGHT_SUPER;
    }

    /** @param key null: none */
    static void bind(KeyMapping mapping, InputConstants.Key key) {
        bind(mapping, key == null ? null : new SpellBinding(key.getName(), modifier()));
    }

    private static void bind(KeyMapping mapping, SpellBinding key) {
        ClientServices.HUD.bind(mapping, key == null ? InputConstants.UNKNOWN : InputConstants.getKey(key.key()), key == null ? "" : key.modifier());
        KeyMapping.resetMapping();
    }

    /** @param key null: none */
    static void bind(SpellKey spell, InputConstants.Key key) {
        Map<SpellKey, SpellBinding> keys = new LinkedHashMap<>(SkillsConfig.keys());
        if (key == null) {
            keys.remove(spell);
        } else {
            keys.put(spell, new SpellBinding(key.getName(), modifier()));
        }
        SkillsConfig.preview(SkillsConfig.values().with(SkillsConfig.KEYS, Collections.unmodifiableMap(keys)));
    }

    /** Puts the keys of the controls back as they were when the book was opened. */
    void restore() {
        List<KeyMapping> mappings = SkillKeys.mappings();
        List<SpellBinding> now = current();
        for (int i = 0; i < mappings.size(); i++) {
            if (!Objects.equals(now.get(i), before.get(i))) {
                bind(mappings.get(i), before.get(i));
            }
        }
    }

    /** Writes the controls of the game, if anything changed. */
    void save() {
        if (!current().equals(before)) {
            Minecraft.getInstance().options.save();
        }
    }
}
