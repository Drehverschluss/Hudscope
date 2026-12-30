package com.drehverschluss.hudscope.state;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.ArtifactSource;
import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.RollSource;
import com.drehverschluss.hudscope.compat.TemperatureSource;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.platform.Services;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Example data for the layout editor, so every part of the HUD can be seen and placed: the cast bar half full, two artifacts, one class
 * resource, two of four roll charges (only with Combat Roll), the temperature readout (only with a temperature mod) and the example effects of the config screen ({@link SampleEffects}).
 * Like the example effects they are only drawn; the player and the server never get them. The skill row, the orbs and everything in the
 * belt show the player's own values.
 */
public final class EditorSamples {
    /** The id of the example cast; the cast bar only needs a spell id that is not in the skill row. */
    private static final ResourceLocation SPELL = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "editor_example");
    /** Purple, the colour of the arcane school of Spell Engine and close to the ender school of Iron's Spells. */
    private static final int SPELL_COLOR = 0xFF66FF;
    private static final float HALF = 0.5f;
    /** The example class resource: 3 of 5 stacks, as Arcane Charge or Rage would show them. */
    private static final int STACKS = 3;
    private static final int MAX_STACKS = 5;
    /** The example roll charges: two of four ready, the third one recharging. */
    private static final int ROLLS_READY = 2;
    private static final int ROLLS_MAX = 4;
    private static final int ROLL_ELAPSED = 12;
    private static final int ROLL_TOTAL = 20;
    /** Artifacts of the mod Artifacts if it is there, else vanilla items in their place. */
    private static final String[] ARTIFACTS = {"artifacts:panic_necklace", "artifacts:chorus_totem"};
    private static final Item[] STAND_INS = {Items.TOTEM_OF_UNDYING, Items.ENDER_PEARL};

    private static boolean on;

    private EditorSamples() {}

    public static boolean on() {
        return on;
    }

    /** Switches the examples on or off, the example effects with them. */
    public static void set(boolean show) {
        if (on != show) {
            on = show;
            SampleEffects.set(show);
            StateCollector.refresh();
        }
    }

    /**
     * What a part needs that is missing, for the layout editor (it draws the part grey with this hint); null: nothing is missing. The cast
     * bar and the skill bars need Spell Engine or Iron's Spells, the roll charges Combat Roll, the artifacts the mod Artifacts, the temperature readout Cold Sweat, the class resources a mod with an effect
     * of {@code class_resources.json}.
     */
    public static Component missing(HudPart part) {
        return switch (part) {
            case CAST_BAR, SKILL_BAR_2, SKILL_BAR_3 -> HudSources.skills().isEmpty() ? Component.translatable("hudscope.editor.needs_spell_mod") : null;
            case ROLL_CHARGES -> HudSources.roll() == RollSource.NONE ? needs("Combat Roll") : null;
            case ARTIFACTS -> HudSources.artifacts() == ArtifactSource.NONE ? needs("Artifacts") : null;
            case TEMPERATURE -> HudSources.temperature() == TemperatureSource.NONE ? needs("Cold Sweat") : null;
            case CLASS_RESOURCES -> ClassResources.effects().isEmpty() ? Component.translatable("hudscope.editor.needs_class_mod") : null;
            default -> null;
        };
    }

    private static Component needs(String mod) {
        return Component.translatable("hudscope.editor.needs", mod);
    }

    /** The state with the examples in it, if they are on. */
    static HudState apply(HudState s) {
        if (!on || s == null) {
            return s;
        }
        HudState.Skills k = s.skills();
        HudState.Skills skills = new HudState.Skills(k.rowVisible(), k.bars(), new HudState.Cast(SPELL, HALF, 0, SPELL_COLOR, false), k.message(),
                k.target());
        return new HudState(s.gameMode(), s.creativeLayout(),
                s.health(), s.maxHealth(), s.absorption(), s.heart(), s.hardcore(),
                s.food(), s.saturation(), s.exhaustion(), s.hungerEffect(),
                s.air(), s.maxAir(), s.airShown(),
                s.armor(), s.toughness(),
                s.xpProgress(), s.xpLevel(), s.xpShown(),
                s.hotbar(), s.selected(), s.offhand(),
                s.vehicle(), s.mana(), s.stamina(), HudSources.roll().example(ROLLS_READY, ROLLS_MAX, ROLL_ELAPSED, ROLL_TOTAL), skills, s.preview(), resources(s), s.effects(), artifacts(), temperature(s), s.movement());
    }

    /** The player's class resources; without any, the first one the game knows, else a vanilla effect in its place. */
    private static List<HudState.Resource> resources(HudState s) {
        if (!s.resources().isEmpty()) {
            return s.resources();
        }
        Holder<MobEffect> effect = ClassResources.effects().stream().findFirst().orElse(MobEffects.HERO_OF_THE_VILLAGE);
        return List.of(new HudState.Resource(effect, 0, STACKS, MAX_STACKS, -1));
    }

    private static List<ItemStack> artifacts() {
        ItemStack[] stacks = new ItemStack[ARTIFACTS.length];
        boolean mod = Services.PLATFORM.isModLoaded("artifacts");
        for (int i = 0; i < stacks.length; i++) {
            Item item = mod ? BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(ARTIFACTS[i])).orElse(STAND_INS[i]) : STAND_INS[i];
            stacks[i] = new ItemStack(item);
        }
        return List.of(stacks);
    }

    /**
     * The readout needs the textures of the temperature mod: with one, its values (or calm ones before it sends any), with the icon shown;
     * without one, none.
     */
    private static HudState.Temperature temperature(HudState s) {
        HudState.Temperature t = s.temperature();
        if (HudSources.temperature() == TemperatureSource.NONE) {
            return t;
        }
        if (!t.present()) {
            return new HudState.Temperature(true, 0, 0, 0, 0, false, false, false, 20, true, 0, 0, 0xFFFFFF, true, false, true, false, false, 0, 0);
        }
        if (t.icon()) {
            return t;
        }
        return new HudState.Temperature(true, t.body(), t.freeze(), t.scorch(), t.frozen(), t.showFrozen(), t.bobbing(), t.thermometer(), t.world(),
                t.celsius(), t.offset(), t.severity(), t.worldColor(), true, t.readout(), t.gauge(), t.highContrast(), t.itemNameUp(), t.coldHitAt(),
                t.heatHitAt());
    }
}
