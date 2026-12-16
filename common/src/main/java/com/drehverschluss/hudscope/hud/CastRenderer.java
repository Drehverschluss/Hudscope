package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.hud.belt.BeltRenderer;
import com.drehverschluss.hudscope.hud.belt.BeltStyle;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * What Spell Engine shows while casting: the cast bar above the belt ({@link #bar}, in HUD pixels) and its messages and the
 * name of the target ({@link #texts}, in GUI pixels like the item name, so they stay readable if the HUD is drawn smaller).
 */
public final class CastRenderer {
    static final float FADE_IN_MS = 80f;
    static final float FADE_OUT_MS = 180f;
    /** Minecraft's font draws a text with almost no alpha opaque; Spell Engine uses the same limit. */
    private static final int MIN_TEXT_ALPHA = 10;
    /** Free pixels beside a message, as wide as the text background. */
    private static final int MESSAGE_GAP = 2;

    private static HudState.Cast shown;
    private static float shownProgress;
    private static float alpha;
    private static long lastFrame;
    private static Component raisedMessage;

    private CastRenderer() {}

    // ------------------------------------------------------------------------------------------------ cast bar

    /**
     * Every frame before the HUD is drawn: fades in quickly; after the cast it fades out with its last fill, unless a message needs the
     * line.
     */
    public static void update(HudState.Skills skills, float partialTick) {
        long now = Util.getMillis();
        float elapsed = Math.min(now - lastFrame, 100L);
        lastFrame = now;
        if (skills.cast() != null) {
            shown = skills.cast();
            shownProgress = shown.progress(partialTick);
            alpha = Math.min(1f, alpha + elapsed / FADE_IN_MS);
        } else {
            alpha = skills.message() != null ? 0f : Math.max(0f, alpha - elapsed / FADE_OUT_MS);
        }
    }

    /** What the frame of the bar has beyond its place (horns ...), behind everything on the belt and the artifacts. */
    public static void overhang(GuiGraphics g, Layout l) {
        if (shown == null || alpha <= 0f) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1f, 1f, 1f, alpha);
        ThemeDraw.overhang(g, ThemeManager.part(ThemePart.CASTBAR), l.castbarX(), l.castbarY(), ThemeDraw.Clip.NONE);
        g.setColor(1f, 1f, 1f, 1f);
    }

    /** The frame in its place and the fill ({@link #update} first). */
    public static void bar(GuiGraphics g, Layout l) {
        if (shown == null || alpha <= 0f) {
            return;
        }
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.setColor(1f, 1f, 1f, alpha);
        ThemeDraw.blit(g, ThemeManager.part(ThemePart.CASTBAR), l.castbarX(), l.castbarY());
        g.setColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
        int width = Math.round(Layout.CASTBAR_FILL_WIDTH * shownProgress);
        if (width > 0) {
            int opacity = Math.round(alpha * 255f) << 24;
            int color = shown.color() & 0xFFFFFF;
            int light = BeltStyle.mix(color, 0xFFFFFF, BeltStyle.CASTBAR_LIGHT) & 0xFFFFFF;
            int x = l.castbarX() + Layout.CASTBAR_FILL_X;
            int y = l.castbarY() + Layout.CASTBAR_FILL_Y;
            g.drawManaged(() -> {
                g.fill(x, y, x + width, y + 1, opacity | light);
                g.fill(x, y + 1, x + width, y + Layout.CASTBAR_FILL_HEIGHT, opacity | color);
            });
        }
    }

    // ------------------------------------------------------------------------------------------------ texts

    /**
     * Message: on the line of the cast bar; above the action bar during a cast (between the bar and the item name is no room
     * for a line) or if it would cover artifacts, the attack indicator or class resources. A message that moved up once stays
     * there. Target name: above the action bar, a raised message then one line higher.
     */
    public static void texts(GuiGraphics g, Layout l, HudScale scale, HudState s, float partialTick) {
        HudState.Skills skills = s.skills();
        int middle = g.guiWidth() / 2;
        int raisedY = g.guiHeight() - l.raisedTextUp(scale);
        if (!skills.target().isEmpty()) {
            text(g, Component.literal(skills.target()), middle, raisedY, 255);
            raisedY -= Layout.RAISED_TEXT_PITCH;
        }
        HudState.Message message = skills.message();
        if (message == null) {
            raisedMessage = null;
            return;
        }
        if (skills.cast() != null || Minecraft.getInstance().font.width(message.text()) / 2 + MESSAGE_GAP > messageRoom(l, scale, s)) {
            raisedMessage = message.text();
        }
        int y = raisedMessage == message.text() ? raisedY : g.guiHeight() - l.messageUp(scale);
        text(g, message.text(), middle, y, Math.round(message.opacity(partialTick) * 255f));
    }

    /** Free GUI pixels on the line of the cast bar from the middle to the nearest thing beside it. */
    private static double messageRoom(Layout l, HudScale scale, HudState s) {
        int right = ResourceRenderer.visible() ? l.resourceX() - l.cx() : Integer.MAX_VALUE;
        int temperature = TemperatureRenderer.shown(s) ? l.cx() - l.temperatureRight() : Integer.MAX_VALUE;
        return Math.min(Math.min(BeltRenderer.roomLeft(l, s.artifacts()), temperature), right) * scale.hud() / scale.gui();
    }

    /** Like Spell Engine: with shadow, and with the text background of the accessibility options. */
    private static void text(GuiGraphics g, Component text, int middle, int y, int opacity) {
        if (opacity < MIN_TEXT_ALPHA) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        int width = font.width(text);
        int x = middle - width / 2;
        int background = mc.options.getBackgroundColor(0);
        if (background != 0) {
            g.fill(x - 2, y - 2, x + width + 2, y + font.lineHeight + 1, background);
        }
        g.drawString(font, text, x, y, opacity << 24 | 0xFFFFFF);
    }
}
