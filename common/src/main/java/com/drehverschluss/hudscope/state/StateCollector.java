package com.drehverschluss.hudscope.state;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.theme.ThemeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/**
 * Builds a {@link HudState} at the end of every client tick and keeps the last two, so the renderer can blend them
 * for the frame ({@link #frame}). Runs on the render thread only.
 */
public final class StateCollector {
    /** Effect of More RPG Library. */
    private static final ResourceLocation FATAL_POISON = ResourceLocation.fromNamespaceAndPath("mrpg_lib", "fatal_poison");

    private static HudState previous;
    private static HudState current;

    private StateCollector() {}

    /** End of a client tick. */
    public static void tick() {
        HudSources.tick();
        // the dimension of the world shown: a change (joining, portal, respawn) switches the theme at once
        Minecraft mc = Minecraft.getInstance();
        ThemeManager.tick(mc.level != null ? mc.level.dimension().location() : null);
        HudState next = collect();
        previous = current != null && next != null ? current : next;
        current = next;
    }

    /**
     * The state for this frame, blended between the last two ticks; null without a player. Before the first tick of a
     * world the state is collected at once, so the HUD has no empty frame.
     */
    public static HudState frame(float partialTick) {
        if (current == null) {
            current = collect();
            previous = current;
        }
        if (current == null) {
            return null;
        }
        return Interpolation.between(previous, current, partialTick);
    }

    /** Collects at once, without blending from the state before. */
    public static void refresh() {
        current = collect();
        previous = current;
    }

    /** The state of the last tick, unblended (null without a player). */
    public static HudState latest() {
        return current;
    }

    static HudState collect() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer local = mc.player;
        if (local == null || mc.gameMode == null) {
            return null;
        }
        // vanilla Gui.getCameraPlayer(): health, hunger, armor, air, hotbar and mount follow the camera player
        Player camera = mc.getCameraEntity() instanceof Player p ? p : local;
        GameType mode = mc.gameMode.getPlayerMode();
        boolean survival = mc.gameMode.canHurtPlayer();

        float health = camera.getHealth();
        float maxHealth = Math.max(camera.getMaxHealth(), health);
        FoodData food = camera.getFoodData();
        boolean airShown = survival && (camera.isEyeInFluid(FluidTags.WATER) || camera.getAirSupply() < camera.getMaxAirSupply());

        PlayerRideableJumping jumping = local.jumpableVehicle();
        boolean xpShown = jumping == null && survival && local.getXpNeededForNextLevel() > 0;

        List<ItemStack> hotbar = new ArrayList<>(9);
        for (int i = 0; i < 9; i++) {
            hotbar.add(camera.getInventory().items.get(i).copy());
        }

        HudState.Vehicle vehicle = HudState.Vehicle.NONE;
        boolean mountHealth = camera.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth();
        if (mountHealth || jumping != null) {
            LivingEntity mount = mountHealth ? (LivingEntity) camera.getVehicle() : null;
            vehicle = new HudState.Vehicle(mountHealth, mount != null ? mount.getHealth() : 0, mount != null ? mount.getMaxHealth() : 0,
                    jumping != null, jumping != null ? local.getJumpRidingScale() : 0, jumping != null && jumping.getJumpCooldown() > 0);
        }

        // the examples of the layout editor, if it shows them
        return EditorSamples.apply(new HudState(mode, !survival,
                health, maxHealth, camera.getAbsorptionAmount(), heart(camera), camera.level().getLevelData().isHardcore(),
                food.getFoodLevel(), food.getSaturationLevel(), food.getExhaustionLevel(), camera.hasEffect(MobEffects.HUNGER),
                camera.getAirSupply(), camera.getMaxAirSupply(), airShown,
                camera.getArmorValue(), (float) camera.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
                local.experienceProgress, local.experienceLevel, xpShown,
                List.copyOf(hotbar), camera.getInventory().selected, camera.getOffhandItem().copy(),
                vehicle,
                read("mana", camera, p -> HudSources.mana().read(p), HudState.Mana.ABSENT),
                read("stamina", camera, p -> HudSources.stamina().read(p), HudState.Stamina.ABSENT),
                read("roll", camera, p -> HudSources.roll().read(p), HudState.Roll.ABSENT),
                read("skills", camera, p -> HudSources.skills().read(p), HudState.Skills.ABSENT),
                read("food preview", camera, p -> HudSources.food().read(p), HudState.FoodPreview.NONE),
                ClassResources.read(local),
                ActiveEffects.read(local),
                read("artifacts", camera, p -> HudSources.artifacts().read(p), List.of()),
                read("temperature", camera, p -> HudSources.temperature().read(p), HudState.Temperature.ABSENT),
                PlayerMovement.read(camera)));
    }

    /**
     * Fatal poison first, because unlike poison it does not stop at half a heart. Then like vanilla {@code Gui.HeartType.forPlayer}
     * (package-private there): poison, wither, frozen.
     */
    static HudState.HeartKind heart(Player player) {
        if (BuiltInRegistries.MOB_EFFECT.getHolder(FATAL_POISON).filter(player::hasEffect).isPresent()) {
            return HudState.HeartKind.FATALLY_POISONED;
        }
        if (player.hasEffect(MobEffects.POISON)) {
            return HudState.HeartKind.POISONED;
        }
        if (player.hasEffect(MobEffects.WITHER)) {
            return HudState.HeartKind.WITHERED;
        }
        return player.isFullyFrozen() ? HudState.HeartKind.FROZEN : HudState.HeartKind.NORMAL;
    }

    private static boolean sourceFailed;

    /** A source of another mod must never break the HUD: on an exception it counts as absent (logged once). */
    private static <T> T read(String what, Player player, Function<Player, T> source, T absent) {
        try {
            T value = source.apply(player);
            return value != null ? value : absent;
        } catch (RuntimeException | LinkageError e) {
            if (!sourceFailed) {
                sourceFailed = true;
                Constants.LOG.error("Hudscope: reading the {} source failed, showing it as absent", what, e);
            }
            return absent;
        }
    }
}
