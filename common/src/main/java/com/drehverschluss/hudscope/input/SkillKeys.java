package com.drehverschluss.hudscope.input;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.SkillBar;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.SkillsConfig;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.skill.SkillAssignment;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.drehverschluss.hudscope.skill.SpellKey;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * The keys of Hudscope for the skill slots, all unbound by default: nine for each bar and one for the next bar, in the controls of the game,
 * and the keys of single spells ({@link SkillsConfig#keys()}), which are not listed there.
 * <p>
 * A key starts what is in its slot when it is pressed and holds it until it is let go ({@link HeldSpell}). Everything ends as well when a
 * screen opens, the window loses the focus, the bars change places, the player dies or comes into another dimension. A key that is still held
 * then does nothing until it is pressed again.
 */
public final class SkillKeys {
    private static final String CATEGORY = "key.categories.hudscope.skills";
    public static final String PREFIX = "key.hudscope.";

    /** The keys by bar and slot, both from 0. */
    private static final KeyMapping[][] SLOTS = new KeyMapping[SkillAssignment.BARS][SkillAssignment.SLOTS];
    public static final KeyMapping NEXT_BAR = new KeyMapping(PREFIX + "next_bar", InputConstants.UNKNOWN.getValue(), CATEGORY);

    static {
        for (int bar = 0; bar < SLOTS.length; bar++) {
            for (int slot = 0; slot < SLOTS[bar].length; slot++) {
                SLOTS[bar][slot] = new KeyMapping(PREFIX + "skill." + (bar + 1) + "." + (slot + 1), InputConstants.UNKNOWN.getValue(), CATEGORY);
            }
        }
    }

    /** A pressed key. */
    private static final class Hold {
        private final SpellKey spell;
        /** What it holds; null: nothing (any more), the key only has to be let go. */
        private HeldSpell held;
        private boolean ticked;

        private Hold(SpellKey spell, HeldSpell held) {
            this.spell = spell;
            this.held = held;
        }

        private void end() {
            HeldSpell ending = held;
            held = null;
            if (ending != null) {
                ending.stop();
            }
        }
    }

    private static final Map<KeyMapping, Hold> HOLDS = new LinkedHashMap<>();
    /** The mappings for the keys of single spells; they are kept, because the game never forgets a mapping. */
    private static final Map<SpellKey, KeyMapping> SPELLS = new HashMap<>();
    private static Map<SpellKey, SpellBinding> seenBindings = Map.of();
    private static LocalPlayer seenPlayer;
    private static int seenArrangement;

    private SkillKeys() {}

    /** The mappings for the controls of the game. */
    public static List<KeyMapping> mappings() {
        List<KeyMapping> all = new ArrayList<>();
        for (KeyMapping[] bar : SLOTS) {
            all.addAll(List.of(bar));
        }
        all.add(NEXT_BAR);
        return all;
    }

    /** The key of a slot in the controls of the game, both from 0. */
    public static KeyMapping slotKey(int bar, int slot) {
        return SLOTS[bar][slot];
    }

    /** The key the player gave to this spell itself; null: none. */
    public static KeyMapping spellKey(SpellKey spell) {
        updateSpellKeys();
        return SkillsConfig.keys().containsKey(spell) ? SPELLS.get(spell) : null;
    }

    /** A key for a slot or for the next bar: in a slot it would press itself. */
    public static boolean isOwn(KeyMapping mapping) {
        return mapping == NEXT_BAR || mapping.getName().startsWith(PREFIX + "skill.");
    }

    /** False for the keys of Hudscope that do nothing with the way the bars use their keys. */
    static boolean works(KeyMapping mapping) {
        if (mapping == NEXT_BAR) {
            return HudscopeConfig.sharedKeys();
        }
        for (int bar = 0; bar < SLOTS.length; bar++) {
            for (KeyMapping key : SLOTS[bar]) {
                if (key == mapping) {
                    return KeyOverlaps.acts(bar);
                }
            }
        }
        return true;
    }

    /** The key for what is at this place now (0: the belt), for its slot; null: no key of Hudscope. */
    public static KeyMapping keyAt(int place, int slot, SpellKey spell) {
        if (place == 0 || !HudscopeConfig.sharedKeys()) {
            KeyMapping key = SLOTS[place][slot];
            if (!key.isUnbound()) {
                return key;
            }
        }
        KeyMapping own = SkillsConfig.keys().containsKey(spell) ? SPELLS.get(spell) : null;
        return own != null && !own.isUnbound() ? own : null;
    }

    /** The key of the hotbar that is on the same key; null: none. */
    public static KeyMapping hotbarKey(KeyMapping key) {
        for (KeyMapping hotbar : Minecraft.getInstance().options.keyHotbarSlots) {
            if (KeyStates.sameKey(key, hotbar)) {
                return hotbar;
            }
        }
        return null;
    }

    /** Start of a client tick, before the game and the other mods read their keys. */
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        SkillBar bar = HudSources.skills();
        updateSpellKeys();
        if (player != seenPlayer) {
            seenPlayer = player;
            endAll();
        }
        if (player == null) {
            HOLDS.clear();
            return;
        }
        bar.tickKeys();
        boolean ready = mc.screen == null && mc.getOverlay() == null && mc.isWindowActive() && player.isAlive() && !player.isSpectator()
                && HudscopeConfig.enabled() && HudscopeConfig.skillBook();
        boolean shared = HudscopeConfig.sharedKeys();
        if (!ready) {
            endAll();
            drain();
            return;
        }
        if (KeyStates.takeClicks(NEXT_BAR) > 0 && shared) {
            bar.nextBar();
        }
        if (bar.arrangement() != seenArrangement) {
            seenArrangement = bar.arrangement();
            endAll();
        }
        for (int place = 0; place < SLOTS.length; place++) {
            for (int slot = 0; slot < SLOTS[place].length; slot++) {
                KeyMapping key = SLOTS[place][slot];
                if (KeyStates.takeClicks(key) > 0 && (place == 0 || !shared)) {
                    press(bar, key, bar.spellAt(place, slot));
                }
            }
        }
        for (SpellKey spell : seenBindings.keySet()) {
            KeyMapping key = SPELLS.get(spell);
            if (KeyStates.takeClicks(key) > 0 && bar.has(spell)) {
                press(bar, key, spell);
            }
        }
        hold();
    }

    /** The game repeats the presses of a held key, so a key that is held already does not count. */
    private static void press(SkillBar bar, KeyMapping key, SpellKey spell) {
        if (spell == null || HOLDS.containsKey(key)) {
            return;
        }
        // Spell Engine's key for using the hotbar instead of the spells
        if (bar.bypassed() && hotbarKey(key) != null) {
            return;
        }
        boolean twice = HOLDS.values().stream().anyMatch(h -> h.held != null && h.spell.equals(spell));
        boolean blocked = twice || !spell.isControl() && HudscopeConfig.oneSpellAtATime() && bar.otherModCasts(spell.mod());
        HOLDS.put(key, new Hold(spell, blocked ? null : bar.press(spell, key)));
    }

    private static void hold() {
        Iterator<Map.Entry<KeyMapping, Hold>> holds = HOLDS.entrySet().iterator();
        while (holds.hasNext()) {
            Map.Entry<KeyMapping, Hold> entry = holds.next();
            KeyMapping key = entry.getKey();
            Hold hold = entry.getValue();
            boolean down = key.isDown();
            // the slot has the key now, so the hotbar does not get it as well
            KeyMapping hotbar = hotbarKey(key);
            if (hotbar != null) {
                KeyStates.takeClicks(hotbar);
                hotbar.setDown(false);
            }
            // a key that was tapped between two ticks still counts for one
            if (hold.held != null && (!down && hold.ticked || !hold.held.tick())) {
                hold.end();
            }
            hold.ticked = true;
            if (!down && hold.held == null) {
                holds.remove();
            }
        }
    }

    /** Ends everything; the keys have to be let go before they start something again. */
    private static void endAll() {
        HOLDS.values().forEach(Hold::end);
    }

    /** Presses from the time when the keys do nothing must not count later. */
    private static void drain() {
        for (KeyMapping[] bar : SLOTS) {
            for (KeyMapping key : bar) {
                KeyStates.takeClicks(key);
            }
        }
        KeyStates.takeClicks(NEXT_BAR);
        SPELLS.values().forEach(KeyStates::takeClicks);
    }

    /** The mappings of the single spells follow the file. */
    private static void updateSpellKeys() {
        Map<SpellKey, SpellBinding> bindings = SkillsConfig.keys();
        if (bindings == seenBindings) {
            return;
        }
        seenBindings = bindings;
        SPELLS.forEach((spell, key) -> {
            if (!bindings.containsKey(spell)) {
                ClientServices.HUD.bind(key, InputConstants.UNKNOWN, "");
            }
        });
        bindings.forEach((spell, binding) -> {
            KeyMapping key = SPELLS.computeIfAbsent(spell, s -> new KeyMapping(PREFIX + "spell." + s.mod() + "." + s.spell(), InputConstants.UNKNOWN.getValue(), CATEGORY));
            ClientServices.HUD.bind(key, parse(binding.key()), binding.modifier());
        });
        KeyMapping.resetMapping();
    }

    private static InputConstants.Key parse(String name) {
        try {
            return InputConstants.getKey(name);
        } catch (IllegalArgumentException e) {
            return InputConstants.UNKNOWN;
        }
    }

    /** The label for a slot; empty: no key of Hudscope. */
    public static String label(int place, int slot, SpellKey spell) {
        KeyMapping key = keyAt(place, slot, spell);
        return key != null ? KeyLabels.of(key) : "";
    }
}
