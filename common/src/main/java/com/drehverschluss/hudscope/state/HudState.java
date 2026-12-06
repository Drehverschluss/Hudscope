package com.drehverschluss.hudscope.state;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * Everything the HUD shows, as one unchangeable picture. {@link StateCollector} builds one per client tick;
 * {@link Interpolation} blends the last two for the frame. Values come from the camera player where vanilla uses it
 * (health, hunger, armor, air, hotbar, vehicle), XP from the local player (like vanilla).
 *
 * @param gameMode       game mode of the local player
 * @param creativeLayout true: the player cannot be hurt (creative): belt only, no orbs, no XP, no armor
 * @param health         health points
 * @param maxHealth      maximum health, at least {@code health} (like vanilla)
 * @param absorption     absorption points
 * @param heart          heart kind like the vanilla hearts (poison, wither, frozen)
 * @param hardcore       hardcore world
 * @param food           food level 0-20
 * @param saturation     saturation 0-20
 * @param exhaustion     exhaustion 0-4
 * @param hungerEffect   the Hunger effect is active (vanilla draws other food icons then)
 * @param air            air supply in ticks
 * @param maxAir         maximum air supply
 * @param airShown       vanilla would show the air bubbles (eyes in water or air below max, survival only)
 * @param armor          armor points (0-30)
 * @param toughness      armor toughness (0-20)
 * @param xpProgress     progress to the next level, 0-1
 * @param xpLevel        experience level
 * @param xpShown        vanilla would show the XP bar (survival, not on a jumping mount, level needs XP)
 * @param hotbar         the 9 hotbar stacks (copies)
 * @param selected       selected hotbar slot 0-8
 * @param offhand        offhand stack (copy)
 * @param vehicle        mount health and jump strength
 * @param mana           mana orb source
 * @param stamina        stamina ring source
 * @param roll           combat roll charges
 * @param skills         skill row
 */
public record HudState(
        GameType gameMode, boolean creativeLayout,
        float health, float maxHealth, float absorption, HeartKind heart, boolean hardcore,
        float food, float saturation, float exhaustion, boolean hungerEffect,
        float air, int maxAir, boolean airShown,
        int armor, float toughness,
        float xpProgress, int xpLevel, boolean xpShown,
        List<ItemStack> hotbar, int selected, ItemStack offhand,
        Vehicle vehicle, Mana mana, Stamina stamina, Roll roll, Skills skills) {

    /** Heart kinds as in vanilla {@code Gui.HeartType.forPlayer} (poison before wither before frozen). */
    public enum HeartKind { NORMAL, POISONED, WITHERED, FROZEN }

    /**
     * @param healthShown  the mount has health vanilla shows (living mount)
     * @param health       mount health
     * @param maxHealth    mount maximum health
     * @param jumpShown    riding a mount that can jump
     * @param jumpScale    jump strength 0-1
     * @param jumpCooldown the mount's jump is on cooldown
     */
    public record Vehicle(boolean healthShown, float health, float maxHealth, boolean jumpShown, float jumpScale, boolean jumpCooldown) {
        public static final Vehicle NONE = new Vehicle(false, 0, 0, false, 0, false);
    }

    /**
     * Mana orb values. Prepared for RunelessRPG (phase 6): debt is a negative {@code current}, the blink a point in time.
     *
     * @param present        a mana mod delivers values; false: the right orb shows hunger
     * @param current        current mana; below 0 the player is in mana debt (Borrowed Power): the orb turns red and
     *                       fills with the debt
     * @param max            maximum mana
     * @param debtLimit      how deep the debt can go (the red orb is full there); 0 = unknown, {@code max} is used
     * @param insufficientAt when the last "not enough mana" happened, in {@code Util.getMillis()}; the orb blinks for
     *                       a moment after it; 0 = never
     */
    public record Mana(boolean present, float current, float max, float debtLimit, long insufficientAt) {
        public static final Mana ABSENT = new Mana(false, 0, 0, 0, 0);

        /** Mana without debt limit and blink (simple sources). */
        public Mana(boolean present, float current, float max) {
            this(present, current, max, 0, 0);
        }
    }

    /** @param present a stamina mod delivers values; @param depleted exhausted (ring turns red) */
    public record Stamina(boolean present, float current, float max, boolean depleted) {
        public static final Stamina ABSENT = new Stamina(false, 0, 0, false);
    }

    /** @param present Combat Roll is there; @param progress charging of the next roll 0-1 */
    public record Roll(boolean present, int available, int max, float progress) {
        public static final Roll ABSENT = new Roll(false, 0, 0, 0);
    }

    /**
     * @param rowVisible the belt has the skill row (Spell Engine installed)
     * @param slots      filled skill slots in Spell Engine order, at most 9
     * @param cast       the spell being cast or channelled, null if none
     * @param message    Spell Engine's current message (cooldown, missing mana ...), null if none
     * @param target     name of the target of the spell being cast, empty if it is not to be shown
     */
    public record Skills(boolean rowVisible, List<Slot> slots, Cast cast, Message message, String target) {
        public static final Skills ABSENT = new Skills(false, List.of());
        public static final Skills EMPTY_ROW = new Skills(true, List.of());

        /** Slots only. */
        public Skills(boolean rowVisible, List<Slot> slots) {
            this(rowVisible, slots, null, null, "");
        }

        /** The spell of this slot is being cast or channelled. */
        public boolean casting(int slot) {
            return cast != null && cast.spell().equals(slots.get(slot).spell());
        }

        /** Where a spell comes from (frame colour): spell book, held weapon, relic, armor or set bonus. */
        public enum Origin { CLASS, WEAPON, RELIC, ARMOR, UNKNOWN }

        /**
         * @param spell         spell id
         * @param icon          texture of the icon (full path), null: none
         * @param key           short key name for the pixel font, empty: none
         * @param origin        where the spell comes from
         * @param cooldown      remaining share of the cooldown 0-1 at this tick
         * @param cooldownTicks remaining ticks of the cooldown
         */
        public record Slot(ResourceLocation spell, ResourceLocation icon, String key, Origin origin, float cooldown, int cooldownTicks) {}
    }

    /**
     * @param spell     spell id
     * @param ratio     elapsed share of the cast at this tick, 0-1
     * @param length    length of the cast in ticks
     * @param color     colour of the spell school (RGB)
     * @param channeled channelled spell: the bar runs backwards
     */
    public record Cast(ResourceLocation spell, float ratio, int length, int color, boolean channeled) {
        /** Filled share of the cast bar for this frame. */
        public float progress(float partialTick) {
            float elapsed = Mth.clamp(length > 0 ? ratio + partialTick / length : ratio, 0f, 1f);
            return channeled ? 1f - elapsed : elapsed;
        }
    }

    /** @param text the message; @param ticksLeft how long it stays; @param fadeOut length of the fade at the end in ticks */
    public record Message(Component text, int ticksLeft, int fadeOut) {
        public float opacity(float partialTick) {
            return fadeOut > 0 ? Mth.clamp((ticksLeft - partialTick) / fadeOut, 0f, 1f) : 1f;
        }
    }
}
