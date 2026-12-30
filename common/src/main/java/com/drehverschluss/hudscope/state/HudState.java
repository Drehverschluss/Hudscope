package com.drehverschluss.hudscope.state;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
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
 * @param heart          heart kind (fatal poison, poison, wither, frozen)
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
 * @param preview        what the held food would restore
 * @param resources      class resources the player has, in the order of the config
 * @param effects        status effects that may be shown above the orbs, class resources included
 * @param artifacts      worn artifacts on cooldown (copies)
 * @param temperature    body temperature of a temperature mod (Cold Sweat)
 * @param movement       how the player moves
 */
public record HudState(
        GameType gameMode, boolean creativeLayout,
        float health, float maxHealth, float absorption, HeartKind heart, boolean hardcore,
        float food, float saturation, float exhaustion, boolean hungerEffect,
        float air, int maxAir, boolean airShown,
        int armor, float toughness,
        float xpProgress, int xpLevel, boolean xpShown,
        List<ItemStack> hotbar, int selected, ItemStack offhand,
        Vehicle vehicle, Mana mana, Stamina stamina, Roll roll, Skills skills, FoodPreview preview, List<Resource> resources,
        List<Effect> effects, List<ItemStack> artifacts, Temperature temperature, Movement movement) {

    /** Standing (also against a wall, hovering, falling); sneaking or crawling; everything between; sprinting, gliding, a fast mount. */
    public enum Movement { STILL, SNEAK, WALK, SPRINT }

    /** Fatal Poison of More RPG Library, then the heart kinds of vanilla {@code Gui.HeartType.forPlayer} (poison before wither before frozen). */
    public enum HeartKind { NORMAL, FATALLY_POISONED, POISONED, WITHERED, FROZEN }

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
     * Mana orb values. Debt is a negative {@code current}, the blink a point in time.
     *
     * @param present        a mana mod delivers values; false: the right orb shows hunger
     * @param current        current mana; below 0 the player is in mana debt (Borrowed Power): the orb turns red and
     *                       fills with the debt
     * @param max            maximum mana
     * @param debtLimit      how deep the debt can go (the red orb is full there); 0 = unknown, {@code max} is used
     * @param insufficientAt when the last "not enough mana" happened, in {@code Util.getMillis()}; the orb blinks for
     *                       a moment after it; 0 = never
     * @param displayFactor  the number on the orb is the mana times this (only the number, all other values are not scaled)
     */
    public record Mana(boolean present, float current, float max, float debtLimit, long insufficientAt, double displayFactor) {
        public static final Mana ABSENT = new Mana(false, 0, 0, 0, 0);

        public Mana(boolean present, float current, float max, float debtLimit, long insufficientAt) {
            this(present, current, max, debtLimit, insufficientAt, 1.0);
        }

        /** Mana without debt limit and blink (simple sources). */
        public Mana(boolean present, float current, float max) {
            this(present, current, max, 0, 0);
        }

        public Mana withInsufficientAt(long time) {
            return new Mana(present, current, max, debtLimit, time, displayFactor);
        }
    }

    /**
     * @param kind     whose stamina it is
     * @param depleted exhausted until it is full again (ring turns red)
     */
    public record Stamina(Kind kind, float current, float max, boolean depleted) {
        /** {@code BODY}: running, swimming, gliding (Paraglider); {@code WINGS}: flying with wings (Icarus). */
        public enum Kind { NONE, BODY, WINGS }

        public static final Stamina ABSENT = new Stamina(Kind.NONE, 0, 0, false);

        public boolean present() {
            return kind != Kind.NONE;
        }
    }

    /**
     * @param present           there are charges to show
     * @param available         charges that are ready
     * @param max               all charges
     * @param elapsed           ticks the next charge has been recharging
     * @param total             ticks a charge needs
     * @param color             colour of the arrows (RGB)
     * @param backgroundOpacity opacity of the arrow backgrounds, 0-1
     * @param flash             the arrow flashes when its charge is about to be ready
     * @param key               the key for rolling, null: not shown
     */
    public record Roll(boolean present, int available, int max, float elapsed, int total, int color, float backgroundOpacity, boolean flash,
                       Key key) {
        public static final Roll ABSENT = new Roll(false, 0, 0, 0, 0, 0, 0, false, null);

        /** @param label short name of the key; @param id id of the key, e.g. {@code key.mouse.left} */
        public record Key(String label, String id) {}

        /** Filled share of the charge that is recharging, 0-1. */
        public float progress() {
            return total > 0 ? Mth.clamp(elapsed / total, 0f, 1f) : 1f;
        }

        Roll withElapsed(float ticks) {
            return new Roll(present, available, max, ticks, total, color, backgroundOpacity, flash, key);
        }
    }

    /**
     * The values after eating the held food; a value that does not change (or is not to be previewed) is the current one.
     *
     * @param strength strongest blending of the blinking preview, 0-1; 0: no preview
     */
    public record FoodPreview(float food, float saturation, float health, float strength) {
        public static final FoodPreview NONE = new FoodPreview(0, 0, 0, 0);
    }

    /**
     * A class resource: an effect whose level counts as stacks.
     *
     * @param effect    the effect
     * @param order     place in the config list
     * @param stacks    level of the effect (amplifier + 1)
     * @param maxStacks the number turns gold at this many stacks
     * @param ticksLeft remaining duration, -1: not shown
     */
    public record Resource(Holder<MobEffect> effect, int order, int stacks, int maxStacks, int ticksLeft) {}

    /**
     * A status effect.
     *
     * @param instance  the effect itself, for mods that draw their icon
     * @param left      shown above the health orb (good), else above the mana orb
     * @param level     amplifier + 1
     * @param ticksLeft remaining duration, -1: infinite
     * @param ambient   from a beacon or conduit
     * @param fullTicks whole duration if it is known, else 0
     */
    public record Effect(MobEffectInstance instance, boolean left, int level, int ticksLeft, boolean ambient, int fullTicks) {
        public Holder<MobEffect> effect() {
            return instance.getEffect();
        }
    }

    /**
     * @param rowVisible the belt has the skill row (Spell Engine installed, or there were spells of another mod)
     * @param bars       the slots of the bars, the one in the belt first, then the bars 2 and 3; at most 9 each, free ones between filled
     *                   ones are {@link Slot#FREE}, the ones after the last filled one may be missing (and so may whole bars)
     * @param cast       the spell being cast or channelled that started last, null if none
     * @param message    Spell Engine's current message (cooldown, missing mana ...), null if none
     * @param target     name of the target of the spell being cast, empty if it is not to be shown
     */
    public record Skills(boolean rowVisible, List<List<Slot>> bars, Cast cast, Message message, String target) {
        public static final Skills ABSENT = new Skills(false, List.of(), null, null, "");

        /** The slots of the belt. */
        public List<Slot> slots() {
            return bar(1);
        }

        /** The slots of bar 1 (the one in the belt), 2 or 3. */
        public List<Slot> bar(int number) {
            return number <= bars.size() ? bars.get(number - 1) : List.of();
        }

        /** This spell of this mod is in this bar. @param spell null: any of the mod */
        public boolean shows(String mod, ResourceLocation spell, int number) {
            for (Slot slot : bar(number)) {
                if (slot.mod().equals(mod) && (spell == null || spell.equals(slot.spell()))) {
                    return true;
                }
            }
            return false;
        }

        /** Where a spell comes from (frame colour): spell book, held weapon, relic, armor or set bonus. */
        public enum Origin { CLASS, WEAPON, RELIC, ARMOR, UNKNOWN }

        /**
         * @param mod           id of the spell mod
         * @param spell         spell id
         * @param icon          texture of the icon (full path), null: none
         * @param key           short key name for the pixel font, empty: none
         * @param origin        where the spell comes from
         * @param cooldown      remaining share of the cooldown 0-1 at this tick
         * @param cooldownTicks remaining ticks of the cooldown
         * @param charges       how often the spell can be cast again before its cooldown starts, 0: not shown
         * @param selected      the spell the mod casts with its key for the selected spell (Iron's Spells)
         * @param casting       the spell is being cast or channelled
         * @param bypassed      its key goes to the hotbar right now instead of the spell (sneaking or the bypass key of Spell Engine)
         * @param item          instead of an icon: the item for a function of the controls screen
         * @param sign          instead of an icon and an item: up to three letters on a plain key cap; empty: none
         */
        public record Slot(String mod, ResourceLocation spell, ResourceLocation icon, String key, Origin origin, float cooldown, int cooldownTicks,
                           int charges, boolean selected, boolean casting, boolean bypassed, ItemStack item, String sign) {
            /** A spell. */
            public Slot(String mod, ResourceLocation spell, ResourceLocation icon, String key, Origin origin, float cooldown, int cooldownTicks,
                        int charges, boolean selected, boolean casting, boolean bypassed) {
                this(mod, spell, icon, key, origin, cooldown, cooldownTicks, charges, selected, casting, bypassed, ItemStack.EMPTY, "");
            }

            /** The same while the spell is being cast. */
            public Slot cast() {
                return new Slot(mod, spell, icon, key, origin, cooldown, cooldownTicks, charges, selected, true, bypassed, item, sign);
            }

            /** The same with another key. */
            public Slot withKey(String label, boolean toHotbar) {
                return new Slot(mod, spell, icon, label, origin, cooldown, cooldownTicks, charges, selected, casting, toHotbar, item, sign);
            }

            public static final Slot FREE = new Slot("", null, null, "", Origin.UNKNOWN, 0f, 0, 0, false, false, false);

            public boolean free() {
                return spell == null;
            }
        }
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

    /**
     * Body temperature of a temperature mod (Cold Sweat), with what its own HUD would show.
     *
     * @param present      a temperature mod delivers values
     * @param body         body temperature, smoothed like the temperature mod does it for its own icon (-150 to 150, ±100 hurts)
     * @param freeze       strength 0-1 of the frozen health (Cold Sweat's {@code freeze_hearts})
     * @param scorch       strength 0-1 of the heat (Cold Sweat's {@code heat_vignette}, default +50 to +100), -1: the mod has no such
     *                     effect (then a fixed range)
     * @param frozen       health points that cannot be healed right now (the top of the maximum health)
     * @param showFrozen   the temperature mod shows the frozen health ("Show Frozen Health")
     * @param bobbing      its icons shake when it is dangerous ("Icon Bobbing")
     * @param thermometer  exact numbers are allowed (thermometer worn, or not required on the server)
     * @param world        temperature of the surroundings in the unit of the player, smoothed, without the offset
     * @param celsius      unit °C, else °F
     * @param offset       added to the shown world temperature ("Temperature Offset")
     * @param severity     how cold (-4) or hot (+4) the surroundings are for the player (frame of the coarse display)
     * @param worldColor   colour of the world temperature (RGB)
     * @param icon         the body icon is shown ("Show Body Temperature Icon")
     * @param readout      the body number is shown with a thermometer ("Show Body Temperature Readout")
     * @param gauge        the world temperature is shown ("Show World Temperature Gauge")
     * @param highContrast textures for high contrast
     * @param itemNameUp   the temperature mod lifts vanilla's item name by 4 px ("Custom hotbar layout")
     * @param coldHitAt    last damage from cold, in {@code Util.getMillis()}, 0 = none
     * @param heatHitAt    last damage from heat, the same
     */
    public record Temperature(boolean present, float body, float freeze, float scorch, int frozen, boolean showFrozen, boolean bobbing,
                              boolean thermometer, float world, boolean celsius, int offset, int severity, int worldColor,
                              boolean icon, boolean readout, boolean gauge, boolean highContrast, boolean itemNameUp,
                              long coldHitAt, long heatHitAt) {
        public static final Temperature ABSENT = new Temperature(false, 0, 0, -1, 0, false, false, false, 0, false, 0, 0, 0, false, false, false, false,
                false, 0, 0);

        Temperature blend(Temperature to, float k) {
            if (present != to.present || !to.present) {
                return to;
            }
            return new Temperature(true, body + (to.body - body) * k, freeze + (to.freeze - freeze) * k,
                    scorch < 0 || to.scorch < 0 ? to.scorch : scorch + (to.scorch - scorch) * k, to.frozen, to.showFrozen, to.bobbing,
                    to.thermometer, world + (to.world - world) * k, to.celsius, to.offset, to.severity, to.worldColor, to.icon, to.readout, to.gauge,
                    to.highContrast, to.itemNameUp, to.coldHitAt, to.heatHitAt);
        }
    }

    /** @param text the message; @param ticksLeft how long it stays; @param fadeOut length of the fade at the end in ticks */
    public record Message(Component text, int ticksLeft, int fadeOut) {
        public float opacity(float partialTick) {
            return fadeOut > 0 ? Mth.clamp((ticksLeft - partialTick) / fadeOut, 0f, 1f) : 1f;
        }
    }
}
