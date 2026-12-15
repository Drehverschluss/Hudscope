package com.drehverschluss.hudscope.compat.coldsweat;

import com.momosoftworks.coldsweat.api.temperature.effect.TempEffect;
import com.momosoftworks.coldsweat.api.util.Temperature;
import com.momosoftworks.coldsweat.client.gui.Overlays;
import com.momosoftworks.coldsweat.config.ConfigSettings;
import com.momosoftworks.coldsweat.core.init.ModTempEffects;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * The only class with Cold Sweat types (2.4.5). Public API: {@code Temperature.get/convert}, {@code TempEffect.getEffectFactor}.
 * Internal (may change with an update, so only through {@link ColdSweatSource}'s {@code ModLink}): the capability of the player
 * (effects, thermometer), {@code ConfigSettings} (its switches, units, frozen share) and the colour helpers of its own HUD.
 * <p>
 * The capability classes extend NeoForge types, which the common module cannot compile against; they are reached by method handles.
 */
final class ColdSweatTemperature {
    private static final ResourceLocation FREEZE_HEARTS = ResourceLocation.fromNamespaceAndPath(ColdSweatSource.MOD_ID, "freeze_hearts");
    private static final String PACKAGE = "com.momosoftworks.coldsweat.common.capability.";
    /** {@code EntityTempManager.getTemperatureCap(Entity)}: Optional of the capability. */
    private static final MethodHandle CAPABILITY;
    /** {@code ITemperatureCap.getTempEffects()}: Map of effect type to effect. */
    private static final MethodHandle EFFECTS;
    /** {@code AbstractTempCap.showAdvancedWorldTemp()}: thermometer worn (or not required). */
    private static final MethodHandle THERMOMETER;
    private static final Class<?> ABSTRACT_CAP;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            ClassLoader loader = ColdSweatTemperature.class.getClassLoader();
            Class<?> manager = Class.forName(PACKAGE + "handler.EntityTempManager", false, loader);
            Class<?> cap = Class.forName(PACKAGE + "temperature.ITemperatureCap", false, loader);
            ABSTRACT_CAP = Class.forName(PACKAGE + "temperature.AbstractTempCap", false, loader);
            CAPABILITY = lookup.findStatic(manager, "getTemperatureCap", MethodType.methodType(Optional.class, Entity.class));
            EFFECTS = lookup.findVirtual(cap, "getTempEffects", MethodType.methodType(Map.class));
            THERMOMETER = lookup.findVirtual(ABSTRACT_CAP, "showAdvancedWorldTemp", MethodType.methodType(boolean.class));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cold Sweat's temperature capability is not where Hudscope expects it", e);
        }
    }

    private ColdSweatTemperature() {}

    /** The values of this tick, unsmoothed. */
    static ColdSweatSource.Raw read(Player player) {
        double body = Temperature.get(player, Temperature.Trait.BODY);
        double world = Temperature.get(player, Temperature.Trait.WORLD);
        double min = Temperature.get(player, Temperature.Trait.FREEZING_POINT);
        double max = Temperature.get(player, Temperature.Trait.BURNING_POINT);
        double freeze = 0;
        boolean thermometer = false;
        Object cap = capability(player);
        if (cap != null) {
            Object hearts = effects(cap).get(ModTempEffects.REGISTRY.get(FREEZE_HEARTS));
            // like the effect itself: not in creative or spectator; the factor is 0 outside its range and while immune (grace)
            if (hearts instanceof TempEffect effect && !player.isCreative() && !player.isSpectator()) {
                freeze = Math.max(0, Math.min(1, effect.getEffectFactor(player)));
            }
            thermometer = ABSTRACT_CAP.isInstance(cap) && thermometer(cap);
        }
        boolean celsius = ConfigSettings.UNITS.get() == Temperature.Units.C;
        return new ColdSweatSource.Raw(body, Temperature.convert(world, Temperature.Units.MC, celsius ? Temperature.Units.C : Temperature.Units.F, true),
                min, max, freeze, ConfigSettings.HEARTS_FREEZING_PERCENTAGE.get(), thermometer, celsius, ConfigSettings.TEMP_OFFSET.get(),
                ConfigSettings.TEMP_SMOOTHING.get(), ConfigSettings.SHOW_FROZEN_HEALTH.get(), ConfigSettings.ICON_BOBBING.get(),
                ConfigSettings.BODY_ICON_ENABLED.get(), ConfigSettings.BODY_READOUT_ENABLED.get(), ConfigSettings.WORLD_GAUGE_ENABLED.get(),
                ConfigSettings.HIGH_CONTRAST.get(), ConfigSettings.CUSTOM_HOTBAR_LAYOUT.get());
    }

    /** Severity (-4 to 4) and colour of a shown world temperature, like Cold Sweat's own gauge. */
    static int[] gauge(double world, boolean celsius, double min, double max) {
        double mc = Temperature.convert(world, celsius ? Temperature.Units.C : Temperature.Units.F, Temperature.Units.MC, true);
        return new int[]{Overlays.getGaugeSeverity(mc, min, max), Overlays.getWorldTempColor(mc, min, max)};
    }

    private static Object capability(Player player) {
        try {
            return ((Optional<?>) CAPABILITY.invoke((Entity) player)).orElse(null);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<?, ?> effects(Object cap) {
        try {
            return (Map<?, ?>) EFFECTS.invoke(cap);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean thermometer(Object cap) {
        try {
            return (boolean) THERMOMETER.invoke(cap);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
