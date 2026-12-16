package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.effect.EffectRenderer;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The temperature readout of Cold Sweat (phase 13), at the left end of the line above the belt ({@link Layout#temperatureRight}):
 * <ul>
 *     <li>without a thermometer what Cold Sweat shows at the hotbar: its body icon (10 x 10, its stages) in the frame of the coarse
 *     world temperature (16 x 16, empty while the surroundings are pleasant);</li>
 *     <li>with a thermometer the body icon, to its left the body temperature (0-100) and the temperature around the player with its
 *     unit, in the pixel font and in Cold Sweat's colours.</li>
 * </ul>
 * In creative (belt only) just the temperature around the player, like Cold Sweat, which shows only its world gauge there (the
 * thermometer always counts in creative, the body icon is for players who can be hurt).
 * Cold Sweat's switches for icon, readout and gauge, high contrast, units, offset and icon bobbing apply. The icons are Cold Sweat's
 * own textures, referenced at run time (not in the Hudscope jar). Also: how far Cold Sweat's food effects in the lower right corner
 * have to move up so they are not under the HUD ({@link #foodLift}).
 */
public final class TemperatureRenderer {
    private static final ResourceLocation BODY = texture("body_temp_gauge");
    private static final ResourceLocation BODY_HC = texture("body_temp_gauge_hc");
    private static final ResourceLocation VAGUE = texture("vague_temp_gauge");
    private static final ResourceLocation VAGUE_HC = texture("vague_temp_gauge_hc");
    private static final ResourceLocation VAGUE_ALONE = texture("vague_temp_gauge_standalone");
    private static final ResourceLocation VAGUE_ALONE_HC = texture("vague_temp_gauge_standalone_hc");
    /** Body icon 10 x 10 in a strip of 9 (hot at the top), frame 16 x 16 in a strip of 9. */
    private static final int ICON = 10;
    private static final int ICON_STRIP = 90;
    private static final int FRAME = 16;
    private static final int FRAME_STRIP = 144;
    /** Cold Sweat moves the frame this far up while the surroundings are hot and down while they are cold. */
    private static final int FRAME_SHIFT = 2;
    /** Cold Sweat's colours of the body number: hot, cold, neutral. */
    private static final int BODY_HOT = 0xFFFF7F3D;
    private static final int BODY_COLD = 0xFF40A5FC;
    private static final int BODY_NEUTRAL = 0xFFAFAFAF;
    /** Room between the readout and the food effects of Cold Sweat, and between those and what is below them. */
    private static final int FOOD_GAP = 3;
    /** Where Cold Sweat draws its food effects: 10 px from the lower right corner, 76 wide. */
    private static final int FOOD_MARGIN = 10;
    private static final int FOOD_WIDTH = 76;

    private TemperatureRenderer() {}

    /** The readout is drawn in this frame (Cold Sweat shows its icons only to a player who can be hurt, in creative only the world gauge). */
    public static boolean shown(HudState s) {
        HudState.Temperature t = s.temperature();
        if (!t.present() || !HudscopeConfig.temperatureIndicator()) {
            return false;
        }
        if (s.creativeLayout()) {
            return t.thermometer() && t.gauge();
        }
        return t.icon() || t.gauge() || t.thermometer() && t.readout();
    }

    /** Left edge of the readout in this frame, for texts on the same line ({@code BeltRenderer.roomLeft}); MAX_VALUE: not shown. */
    public static int left(Layout l, HudState s) {
        return shown(s) ? l.temperatureRight() - (s.creativeLayout() ? worldWidth(s.temperature()) : width(s.temperature())) : Integer.MAX_VALUE;
    }

    private static int width(HudState.Temperature t) {
        if (!t.thermometer()) {
            return FRAME;
        }
        int text = Math.max(t.readout() ? PixelFont.width(bodyText(t)) : 0, t.gauge() ? worldWidth(t) : 0);
        return (t.icon() ? ICON : 0) + (text > 0 ? text + 3 : 0);
    }

    public static void render(GuiGraphics g, Layout l, HudState s, long tick) {
        if (!shown(s)) {
            return;
        }
        HudState.Temperature t = s.temperature();
        int right = l.temperatureRight();
        int bottom = l.temperatureBottom();
        if (s.creativeLayout()) {
            String text = worldText(t);
            int worldBob = t.bobbing() && Math.abs(t.severity()) >= 4 && tick % 2 == 0 ? 1 : 0;
            g.drawManaged(() -> PixelFont.draw(g, text, right - PixelFont.width(text), bottom - 7 - worldBob, 0xFF000000 | t.worldColor()));
            return;
        }
        int bob = bob(t, tick);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (!t.thermometer()) {
            // as Cold Sweat: the frame (flames, icicles) in front of the body icon, 2 px up when hot and 2 px down when cold
            if (t.icon()) {
                body(g, t, right - FRAME + 3, bottom - FRAME + 3 - bob);
            }
            if (t.gauge()) {
                ResourceLocation frame = t.icon() ? (t.highContrast() ? VAGUE_HC : VAGUE) : (t.highContrast() ? VAGUE_ALONE_HC : VAGUE_ALONE);
                int severity = Mth.clamp(t.severity(), -4, 4);
                int shift = Mth.clamp(severity, -1, 1) * FRAME_SHIFT;
                g.blit(frame, right - FRAME, bottom - FRAME - bob - shift, 0, 64 - severity * FRAME, FRAME, FRAME, FRAME, FRAME_STRIP);
            }
            RenderSystem.disableBlend();
            return;
        }
        int textRight = right;
        if (t.icon()) {
            body(g, t, right - ICON, bottom - 13 - bob);
            textRight -= ICON + 3;
        }
        int x = textRight;
        int worldBob = t.bobbing() && Math.abs(t.severity()) >= 4 && tick % 2 == 0 ? 1 : 0;
        RenderSystem.disableBlend();
        g.drawManaged(() -> {
            if (t.readout()) {
                String body = bodyText(t);
                float b = Math.round(t.body());
                PixelFont.draw(g, body, x - PixelFont.width(body), bottom - 15, b > 0 ? BODY_HOT : b < 0 ? BODY_COLD : BODY_NEUTRAL);
            }
            if (t.gauge()) {
                String text = worldText(t);
                PixelFont.draw(g, text, x - PixelFont.width(text), bottom - 7 - worldBob, 0xFF000000 | t.worldColor());
            }
        });
    }

    private static String bodyText(HudState.Temperature t) {
        return String.valueOf((int) Math.min(100, Math.abs(Math.round(t.body()))));
    }

    private static int worldNumber(HudState.Temperature t) {
        return (int) t.world() + t.offset();
    }

    private static String worldText(HudState.Temperature t) {
        return worldNumber(t) + "°" + (t.celsius() ? "C" : "F");
    }

    private static int worldWidth(HudState.Temperature t) {
        return PixelFont.width(worldText(t));
    }

    /**
     * Cold Sweat's body icon: the stage of the temperature, and over its lower part the next stage growing in. The same formula as
     * its own HUD: stages from 0 to ±3 between 0 and ±100, ±4 from ±100 on.
     */
    private static void body(GuiGraphics g, HudState.Temperature t, int x, int y) {
        ResourceLocation texture = t.highContrast() ? BODY_HC : BODY;
        int temp = Math.round(t.body());
        double severity = severity((int) t.body());
        int icon = Math.abs(temp) < 100 ? (int) severity : 4 * (int) Math.signum(severity);
        icon = Mth.clamp(icon, -4, 4);
        g.blit(texture, x, y, 0, 40 - icon * ICON, ICON, ICON, ICON, ICON_STRIP);
        if (temp != 0 && Math.abs(temp) < 100) {
            double from = Math.abs((int) severity);
            double to = Math.abs(severity < 0 ? Math.floor(severity) : Math.ceil(severity));
            double share = to > from ? (Math.abs(severity) - from) / (to - from) : 0;
            int rows = (int) Math.ceil(1 + 8 * Mth.clamp(share, 0, 1));
            int next = temp > 0 ? icon : icon - 2;
            g.blit(texture, x, y + ICON - rows, 0, 40 - next * ICON - rows, ICON, rows, ICON, ICON_STRIP);
        }
    }

    /** Stage of the body temperature: 0 to ±3 up to ±100, then up to ±7 at ±150 (fractions between). */
    private static double severity(int temp) {
        int abs = Math.abs(temp);
        double s = abs < 100 ? 3.0 * abs / 100 : 3 + 4.0 * Math.min(abs - 100, 50) / 50;
        return Math.signum(temp) * s;
    }

    /** Like Cold Sweat's icons: from stage 2 a random small jump now and then, from stage 3 every second tick. */
    private static int bob(HudState.Temperature t, long tick) {
        if (!t.bobbing()) {
            return 0;
        }
        int level = Math.min(Math.abs((int) severity((int) t.body())), 3);
        if (level == 3) {
            return (int) (tick % 2);
        }
        return level == 2 && tick % 3 == 0 && (tick * 2654435761L >>> 16) % 10 < 3 ? 1 : 0;
    }

    // ------------------------------------------------------------------------------------------------ Cold Sweat's food effects

    /**
     * How many GUI pixels Cold Sweat's food effects (lower right corner) have to move up so they are not under the right orb or the
     * effects beside it; 0: they are free.
     */
    public static int foodLift(int guiWidth, int guiHeight) {
        HudState s = StateCollector.latest();
        if (s == null || !Hud.isActive()) {
            return 0;
        }
        HudScale scale = HudScale.current();
        Layout l = Layout.of(scale.width(), scale.height(), s.skills().rowVisible(), s.creativeLayout());
        double toGui = scale.hud() / scale.gui();
        int left = guiWidth - FOOD_MARGIN - FOOD_WIDTH;
        int right = guiWidth - FOOD_MARGIN;
        int top = guiHeight;
        if (!l.creative()) {
            int orbLeft = (int) Math.floor((l.rightOrbX() - Layout.ORB_UP / 2) * toGui);
            // with the decorations at the outer side of the frame and its crown
            int orbRight = (int) Math.ceil((l.rightOrbX() + Layout.ORB_UP / 2 + 1 + l.orb().left()) * toGui);
            if (right > orbLeft && left < orbRight) {
                top = Math.min(top, guiHeight - scale.toGui(Layout.ORB_UP + l.orb().up()));
            }
        }
        int[] box = EffectRenderer.rightBox();
        if (box != null && right > box[0] * toGui && left < box[2] * toGui) {
            top = Math.min(top, (int) Math.floor(box[1] * toGui));
        }
        int bottom = guiHeight - FOOD_MARGIN;
        return top >= guiHeight ? 0 : Math.max(0, bottom - (top - FOOD_GAP));
    }

    /**
     * Cold Sweat's "Custom hotbar layout" lifts vanilla's item name by 4 px; over Hudscope's HUD it would touch the action bar.
     * GUI pixels to move it back down, 0: nothing to do.
     */
    public static int itemNameShift() {
        HudState s = StateCollector.latest();
        return s != null && s.temperature().present() && s.temperature().itemNameUp() ? ITEM_NAME_SHIFT : 0;
    }

    private static final int ITEM_NAME_SHIFT = 4;

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cold_sweat", "textures/gui/overlay/" + name + ".png");
    }
}
