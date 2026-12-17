package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.state.EditorSamples;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;

/**
 * How the layout editor draws a part the game would not show like this: hidden in the layout (faded, so it can be shown again,
 * {@link HudLayout#ghost}) or of a mod that is missing (grey, only its example data, {@link EditorSamples#missing}). Outside the editor
 * nothing changes. The renderers put {@link #begin} and {@link #end} around everything of a part and use {@link #setColor} instead of
 * {@code GuiGraphics.setColor}, so their own colours are multiplied with the tint.
 */
public final class PartTint {
    private static final float GHOST_ALPHA = 0.4f;
    private static final float GREY = 0.45f;

    private static float red = 1f;
    private static float green = 1f;
    private static float blue = 1f;
    private static float alpha = 1f;

    private PartTint() {}

    /** Starts the part; returns whether it is tinted (give that to {@link #end}). */
    public static boolean begin(GuiGraphics g, HudPart part) {
        if (!HudLayout.editor()) {
            return false;
        }
        boolean ghost = HudLayout.ghost(part);
        boolean grey = EditorSamples.missing(part) != null;
        if (!ghost && !grey) {
            return false;
        }
        g.flush();
        red = green = blue = grey ? GREY : 1f;
        alpha = ghost ? GHOST_ALPHA : 1f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        return true;
    }

    /** Ends the part: draws what is still waiting with the tint, then takes the tint away. */
    public static void end(GuiGraphics g, boolean tinted) {
        if (!tinted) {
            return;
        }
        g.flush();
        red = green = blue = alpha = 1f;
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** {@code GuiGraphics.setColor} multiplied with the tint of the part being drawn. */
    public static void setColor(GuiGraphics g, float r, float gr, float b, float a) {
        g.setColor(r * red, gr * green, b * blue, a * alpha);
    }
}
