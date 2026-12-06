package com.drehverschluss.hudscope.compat.appleskin;

import com.drehverschluss.hudscope.compat.FoodSource;
import com.drehverschluss.hudscope.state.HudState;
import java.util.function.Supplier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import squeek.appleskin.helpers.FoodHelper;

/**
 * Asks AppleSkin (tested with 3.0.9) what the held food would restore: the main hand first, then the offhand, only if it can be
 * eaten now. AppleSkin's client options for these previews apply. Its option for the saturation overlay does not: Hudscope
 * always shows the saturation.
 */
final class AppleSkinFood implements FoodSource {
    /** Above this food level the player regenerates anyway, AppleSkin estimates no health then. */
    private static final int REGENERATING_FOOD = 18;

    // the options are NeoForge types, which common does not know; all of them are suppliers
    private final Supplier<?> foodPreview = option("SHOW_FOOD_VALUES_OVERLAY");
    private final Supplier<?> offhand = option("SHOW_FOOD_VALUES_OVERLAY_WHEN_OFFHAND");
    private final Supplier<?> healthPreview = option("SHOW_FOOD_HEALTH_HUD_OVERLAY");
    private final Supplier<?> strength = option("MAX_HUD_OVERLAY_FLASH_ALPHA");

    private static Supplier<?> option(String name) {
        try {
            return (Supplier<?>) Class.forName("squeek.appleskin.ModConfig").getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean on(Supplier<?> option) {
        return (Boolean) option.get();
    }

    @Override
    public HudState.FoodPreview read(Player player) {
        boolean showFood = on(foodPreview);
        boolean showHealth = on(healthPreview) && healthKnown(player);
        if (!showFood && !showHealth) {
            return HudState.FoodPreview.NONE;
        }
        FoodProperties food = edible(player.getMainHandItem(), player);
        if (food == null && on(offhand)) {
            food = edible(player.getOffhandItem(), player);
        }
        if (food == null) {
            return HudState.FoodPreview.NONE;
        }
        FoodData data = player.getFoodData();
        float level = data.getFoodLevel();
        float saturation = data.getSaturationLevel();
        float health = player.getHealth();
        if (showFood) {
            level = Math.clamp(level + food.nutrition(), 0f, 20f);
            saturation = Math.clamp(saturation + food.saturation(), 0f, level);
        }
        if (showHealth) {
            health = Math.min(health + FoodHelper.getEstimatedHealthIncrement(player, food), Math.max(health, player.getMaxHealth()));
        }
        return new HudState.FoodPreview(level, saturation, health, ((Number) strength.get()).floatValue());
    }

    private static FoodProperties edible(ItemStack stack, Player player) {
        if (stack.isEmpty()) {
            return null;
        }
        FoodHelper.QueriedFoodResult result = FoodHelper.query(stack, player);
        return result != null && FoodHelper.canConsume(player, result.modifiedFoodProperties) ? result.modifiedFoodProperties : null;
    }

    /** Other sources of healing or damage make the estimate useless. */
    private static boolean healthKnown(Player player) {
        return player.level().getDifficulty() != Difficulty.PEACEFUL && player.getFoodData().getFoodLevel() < REGENERATING_FOOD
                && !player.hasEffect(MobEffects.POISON) && !player.hasEffect(MobEffects.WITHER) && !player.hasEffect(MobEffects.REGENERATION);
    }
}
