package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.layout.HudLayout;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * The GUI scale the HUD is drawn with. Normally the one of the game. If the GUI is narrower than the belt with everything attached to it
 * ({@link HudLayout#groupWidth()}, {@link #MIN_WIDTH} in the default layout; for example 1366 x 768 with GUI scale 3 = 455), the HUD does
 * not fit and is drawn as if the GUI scale were one step smaller, if needed more steps. Detached parts are only kept on the screen: the pose is scaled by {@code hud / gui} around the screen origin and the {@link Layout}
 * gets the GUI size of the smaller scale, computed like vanilla does. So every HUD pixel stays a whole number of screen
 * pixels on the screen pixel grid, and the HUD stays at the middle of the bottom edge. The sizes of the parts do not count here
 * ({@code HudSizes} fits them into what is left): otherwise a larger belt would only bring a smaller step and look as before.
 *
 * @param gui    GUI scale of the game (screen pixels per GUI pixel)
 * @param hud    scale of the HUD (screen pixels per HUD pixel), at most {@code gui}
 * @param width  screen width in HUD pixels
 * @param height screen height in HUD pixels
 */
public record HudScale(double gui, double hud, int width, int height) {
    /** In the default layout the HUD is 470 wide (orb frames from cx - 235 to cx + 234), plus 2 px on both sides. */
    public static final int MIN_WIDTH = 474;

    public static HudScale current() {
        Window window = Minecraft.getInstance().getWindow();
        return of(window.getWidth(), window.getHeight(), window.getGuiScale());
    }

    /** @param screenWidth screen size in screen pixels */
    public static HudScale of(int screenWidth, int screenHeight, double gui) {
        return of(screenWidth, screenHeight, gui, HudLayout.groupWidth());
    }

    /** @param min the GUI width the HUD needs ({@link HudLayout#groupWidth()}; the layout editor asks with {@link #MIN_WIDTH}) */
    public static HudScale of(int screenWidth, int screenHeight, double gui, int min) {
        double hud = gui;
        while (hud > 1 && Mth.ceil(screenWidth / hud) < min) {
            // the next smaller whole number (also from a fractional scale some mods allow)
            hud = Math.max(1, Math.ceil(hud) - 1);
        }
        return new HudScale(gui, hud, Mth.ceil(screenWidth / hud), Mth.ceil(screenHeight / hud));
    }

    /** The HUD is drawn smaller than the rest of the GUI. */
    public boolean reduced() {
        return hud < gui;
    }

    /** Switches the pose to HUD pixels; the caller pushes and pops. Uniform in all axes, so item lighting stays the same. */
    public void apply(GuiGraphics g) {
        if (reduced()) {
            float factor = (float) (hud / gui);
            g.pose().scale(factor, factor, factor);
        }
    }

    /** A height in HUD pixels as GUI pixels, rounded up. */
    public int toGui(int hudPixels) {
        return reduced() ? Mth.ceil(hudPixels * hud / gui) : hudPixels;
    }
}
