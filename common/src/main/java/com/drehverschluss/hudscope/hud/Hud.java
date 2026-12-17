package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.SkillSource;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.GameType;

/**
 * When Hudscope replaces the vanilla HUD. The loader part asks this for its layer wrappers (vanilla layer or
 * nothing), the extra hidden layers and {@code Gui.leftHeight/rightHeight}; the own layer draws only then.
 */
public final class Hud {
    private static volatile boolean failed;

    private Hud() {}

    /** The HUD is switched on and drawing it did not fail, whether or not a world is shown right now. */
    public static boolean isOn() {
        return !failed && HudscopeConfig.enabled();
    }

    /**
     * True: Hudscope's HUD replaces the vanilla bars. False (config {@code enabled = false}, no player, spectator, or
     * drawing failed once): the vanilla layers draw as without Hudscope, the own layer draws nothing and the text
     * heights stay untouched.
     */
    public static boolean isActive() {
        if (!isOn()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.gameMode != null && mc.gameMode.getPlayerMode() != GameType.SPECTATOR;
    }

    /** Active and the GUI is not hidden with F1 (an own layer gets no vanilla condition, phase 1 report section 2). */
    public static boolean shouldDraw() {
        return isActive() && !Minecraft.getInstance().options.hideGui;
    }

    /**
     * Drawing the HUD threw: fall back to the vanilla HUD until the next {@code /hudscope reload} instead of crashing
     * the game or leaving the player without a HUD.
     */
    public static void fail(Throwable error) {
        if (!failed) {
            failed = true;
            Constants.LOG.error("Hudscope: drawing the HUD failed, showing the vanilla HUD until /hudscope reload", error);
        }
    }

    /** {@code /hudscope reload}: try drawing again after a failure. */
    public static void clearFailure() {
        failed = false;
    }

    /** The belt has the skill slots. */
    public static boolean skillRow() {
        HudState state = StateCollector.latest();
        return state != null ? state.skills().rowVisible() : HudSources.skills() != SkillSource.NONE;
    }

    /**
     * Value for {@code Gui.leftHeight/rightHeight} while active, so the item name and the action bar sit above the HUD; 0 if no part of the
     * HUD is where vanilla draws them (the vanilla height stays).
     */
    public static int textHeight() {
        HudScale scale = HudScale.current();
        return layout(scale).textHeight(scale);
    }

    /** The layout of this moment outside the drawing of the HUD (texts, chat). */
    static Layout layout(HudScale scale) {
        Minecraft mc = Minecraft.getInstance();
        boolean creative = mc.gameMode != null && !mc.gameMode.canHurtPlayer();
        return Layout.of(scale.width(), scale.height(), skillRow(), creative);
    }
}
