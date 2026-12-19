package com.drehverschluss.hudscope.compat.combatroll;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.RollSource;
import com.drehverschluss.hudscope.hud.KeyLabels;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.state.HudState;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * The Combat Roll integration (tested with 2.0.6): charges, cooldown and the look from Combat Roll's client config. Everything
 * is read by reflection, there is no compile dependency. The own widget of Combat Roll is no HUD layer but an event listener,
 * which is unregistered while Hudscope shows the charges.
 */
public final class CombatRollSource implements RollSource {
    public static final String MOD_ID = "combat_roll";

    private static final String WIDGET_LISTENER = "net.combat_roll.neoforge.client.ClientEventsNeoForge";

    private final ModLink link = new ModLink("Combat Roll", "no roll charges, Combat Roll shows its own widget");
    private RollSource roll;

    /** Only call this if Combat Roll is installed. */
    public CombatRollSource() {
        link.run(() -> roll = new Access());
    }

    public ModLink link() {
        return link;
    }

    public void hideOwnDisplay(boolean hide) {
        try {
            ClientServices.HUD.setEventListener(Class.forName(WIDGET_LISTENER), !hide);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public HudState.Roll read(Player player) {
        return link.get(() -> roll.read(player), HudState.Roll.ABSENT);
    }

    @Override
    public HudState.Roll example(int ready, int max, int elapsed, int total) {
        return link.get(() -> roll.example(ready, max, elapsed, total), HudState.Roll.ABSENT);
    }

    /** Classes, methods and fields of Combat Roll, looked up once. */
    private static final class Access implements RollSource {
        private final Method rollManager;
        private final Method cooldown;
        private final Method elapsed;
        private final Method total;
        private final Method available;
        private final Method max;
        private final Field config;
        private final Field arrowColor;
        private final Field backgroundOpacity;
        private final Field flash;
        private final Field showWhenFull;
        private final Field showInCreative;
        private final Field showKey;
        private final Field rollKey;

        Access() {
            try {
                rollManager = Class.forName("net.combat_roll.internals.RollingEntity").getMethod("getRollManager");
                cooldown = rollManager.getReturnType().getMethod("getCooldown");
                Class<?> info = cooldown.getReturnType();
                elapsed = info.getMethod("elapsed");
                total = info.getMethod("total");
                available = info.getMethod("availableRolls");
                max = info.getMethod("maxRolls");
                config = Class.forName("net.combat_roll.client.CombatRollClient").getField("config");
                Class<?> options = config.getType();
                arrowColor = options.getField("hudArrowColor");
                backgroundOpacity = options.getField("hudBackgroundOpacity");
                flash = options.getField("playCooldownFlash");
                showWhenFull = options.getField("showWhenFull");
                showInCreative = options.getField("showHUDInCreative");
                showKey = options.getField("showKeybinding");
                rollKey = Class.forName("net.combat_roll.client.Keybindings").getField("roll");
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        private static HudState.Roll.Key key(KeyMapping mapping) {
            return mapping.isUnbound() ? null : new HudState.Roll.Key(KeyLabels.of(mapping), mapping.saveString());
        }

        @Override
        public HudState.Roll read(Player camera) {
            // only the local player has charges
            LocalPlayer player = Minecraft.getInstance().player;
            if (player == null) {
                return HudState.Roll.ABSENT;
            }
            try {
                Object options = config.get(null);
                Object info = cooldown.invoke(rollManager.invoke(player));
                int ready = (int) available.invoke(info);
                int count = (int) max.invoke(info);
                if (count <= 0 || player.isCreative() && !showInCreative.getBoolean(options) || ready >= count && !showWhenFull.getBoolean(options)) {
                    return HudState.Roll.ABSENT;
                }
                return roll(options, ready, count, (int) elapsed.invoke(info), (int) total.invoke(info));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        public HudState.Roll example(int ready, int count, int ticks, int length) {
            try {
                return roll(config.get(null), ready, count, ticks, length);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        /** These charges with the look of Combat Roll's config. */
        private HudState.Roll roll(Object options, int ready, int count, int ticks, int length) throws IllegalAccessException {
            return new HudState.Roll(true, ready, count, ticks, length, arrowColor.getInt(options) & 0xFFFFFF,
                    Math.clamp(backgroundOpacity.getInt(options) / 100f, 0f, 1f), flash.getBoolean(options),
                    showKey.getBoolean(options) ? key((KeyMapping) rollKey.get(null)) : null);
        }
    }
}
