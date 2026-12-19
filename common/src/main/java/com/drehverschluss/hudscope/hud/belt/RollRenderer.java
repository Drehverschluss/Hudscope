package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.compat.combatroll.CombatRollSource;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.PartTint;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.state.HudState;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The charges of Combat Roll as a row of at most four arrows, with the textures of the installed Combat Roll. With more charges
 * the arrows show the one that is recharging and the ones before it, "+N" counts the ready ones that have no arrow: full arrows
 * plus N are all ready charges. The key for rolling is drawn with Combat Roll's key caps, if its config shows the key.
 * Where they are: {@link Layout#rollX}, in the place of {@code HudPart.ROLL_CHARGES} (the player may move or hide it).
 */
public final class RollRenderer {
    private static final ResourceLocation ARROW = texture("arrow");
    private static final ResourceLocation BACKGROUND = texture("arrow_background");
    private static final ResourceLocation WIDGETS = texture("widgets");
    private static final int WIDGETS_SIZE = 256;

    /** The arrow turns white within the last ticks before its charge is ready. */
    private static final float FLASH_TICKS = 2f;

    // key caps in widgets.png: mouse buttons 10 px wide, other keys a cap with 3 px edges and a middle part of any width
    private static final Map<String, int[]> MOUSE = Map.of("key.mouse.left", new int[] {0, 0}, "key.mouse.right", new int[] {16, 0},
            "key.mouse.middle", new int[] {32, 0}, "key.mouse.4", new int[] {0, 16}, "key.mouse.5", new int[] {16, 16});
    private static final int MOUSE_WIDTH = 10;
    private static final int CAP_V = 32;
    private static final int CAP_EDGE = 3;
    private static final int CAP_RIGHT_U = 13;
    private static final int CAP_MIDDLE_U = 16;
    private static final int CAP_MIDDLE_WIDTH = 16;
    private static final int CAP_TEXT_Y = 2;

    private RollRenderer() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(CombatRollSource.MOD_ID, "textures/hud/" + name + ".png");
    }

    /** Charges before the first arrow. */
    static int skipped(int available, int max) {
        return max <= Layout.ROLLS ? 0 : Mth.clamp(available - Layout.ROLLS + 1, 0, max - Layout.ROLLS);
    }

    public static void render(GuiGraphics g, Layout l, HudState.Roll roll) {
        if (!roll.present() || !l.rollsShown()) {
            return;
        }
        int skipped = skipped(roll.available(), roll.max());
        int arrows = Math.min(roll.max(), Layout.ROLLS);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < arrows; i++) {
            int charge = skipped + i;
            int x = l.rollX(i);
            int size = Layout.ROLL_SIZE;
            PartTint.setColor(g, 1f, 1f, 1f, roll.backgroundOpacity());
            g.blit(BACKGROUND, x, l.rollY(), 0f, 0f, size, size, size, size);
            if (charge < roll.available()) {
                arrow(g, x + 1, l.rollY() + 1, roll.color(), 1f);
            } else if (charge == roll.available()) {
                arrow(g, x + 1, l.rollY() + 1, chargingColor(roll), roll.progress());
            }
        }
        PartTint.setColor(g, 1f, 1f, 1f, 1f);
        key(g, l, roll, arrows);
        RenderSystem.disableBlend();
        if (skipped > 0) {
            String text = "+" + skipped;
            int x = l.rollsRight() - 1 - PixelFont.width(text);
            int y = l.rollY() + Layout.ROLL_SIZE - 1 - PixelFont.HEIGHT;
            g.drawManaged(() -> PixelFont.draw(g, text, x, y, ThemeManager.colors().smallText()));
        }
    }

    /** Width of the key for rolling, 0 if it is not shown. */
    public static int keyWidth(HudState.Roll roll) {
        if (roll.key() == null) {
            return 0;
        }
        return MOUSE.containsKey(roll.key().id()) ? MOUSE_WIDTH : Minecraft.getInstance().font.width(roll.key().label()) + 2 * CAP_EDGE;
    }

    private static void key(GuiGraphics g, Layout l, HudState.Roll roll, int arrows) {
        if (roll.key() == null) {
            return;
        }
        int width = keyWidth(roll);
        int x = l.rollKeyX(width, arrows);
        int y = l.rollKeyY();
        int[] mouse = MOUSE.get(roll.key().id());
        if (mouse != null) {
            widget(g, x, y, mouse[0], mouse[1], width);
            return;
        }
        int right = x + width - CAP_EDGE;
        widget(g, x, y, 0, CAP_V, CAP_EDGE);
        for (int middle = x + CAP_EDGE; middle < right; middle += CAP_MIDDLE_WIDTH) {
            widget(g, middle, y, CAP_MIDDLE_U, CAP_V, Math.min(CAP_MIDDLE_WIDTH, right - middle));
        }
        widget(g, right, y, CAP_RIGHT_U, CAP_V, CAP_EDGE);
        g.drawString(Minecraft.getInstance().font, roll.key().label(), x + CAP_EDGE, y + CAP_TEXT_Y, ThemeManager.colors().smallText());
    }

    private static void widget(GuiGraphics g, int x, int y, int u, int v, int width) {
        g.blit(WIDGETS, x, y, u, v, width, Layout.ROLL_KEY_HEIGHT, WIDGETS_SIZE, WIDGETS_SIZE);
    }

    /** Filled from the bottom, and the fuller the more opaque. */
    private static void arrow(GuiGraphics g, int x, int y, int color, float filled) {
        int size = Layout.ROLL_ARROW_SIZE;
        int rows = Math.round(size * filled);
        if (rows > 0) {
            PartTint.setColor(g, (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, filled);
            g.blit(ARROW, x, y + size - rows, 0f, size - rows, size, rows, size, size);
        }
    }

    private static int chargingColor(HudState.Roll roll) {
        float left = roll.total() - roll.elapsed();
        return roll.flash() && left < FLASH_TICKS ? BeltStyle.mix(roll.color(), 0xFFFFFF, 1f - Math.max(0f, left) / FLASH_TICKS) : roll.color();
    }
}
