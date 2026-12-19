package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ScaledTexture;
import com.drehverschluss.hudscope.theme.ThemeAnimation;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * Draws the graphics of a theme (each a texture of its own): pictures of scale 1 pixel by pixel (NEAREST), pictures with a higher
 * resolution smoothly shrunk to their size in GUI pixels ({@link ScaledTexture}: linear with mipmaps). Everything here is in GUI pixels,
 * and texture coordinates are fractions of the picture, so both draw the same way. The shader colour applies as with every blit, for
 * tinting and fading.
 * <p>
 * A canvas (belt, orb frame) is placed by its box; {@link Clip} cuts it to a part of the box coordinates: the box itself when the
 * decorations are off, one half of the belt for the overlays. Cutting is a smaller quad with the matching texture coordinates, so
 * nothing changes for the scissor state or the batching of other mods.
 */
public final class ThemeDraw {
    private ThemeDraw() {}

    /**
     * A part of the box coordinates (left/top inclusive, right/bottom exclusive).
     */
    public record Clip(int x0, int y0, int x1, int y1) {
        public static final Clip NONE = new Clip(Integer.MIN_VALUE / 2, Integer.MIN_VALUE / 2, Integer.MAX_VALUE / 2, Integer.MAX_VALUE / 2);

        public static Clip box(int width, int height) {
            return new Clip(0, 0, width, height);
        }

        public Clip and(Clip other) {
            return new Clip(Math.max(x0, other.x0), Math.max(y0, other.y0), Math.min(x1, other.x1), Math.min(y1, other.y1));
        }
    }

    /** What of a detached graphic is drawn in one piece: everything with decorations, else its place. */
    public static Clip whole(Graphic graphic) {
        return graphic == null || ThemeManager.decorations() || graphic.sprite() != null ? Clip.NONE : Clip.box(graphic.boxWidth(), graphic.boxHeight());
    }

    /**
     * The place (box) of a graphic at {@code (x, y)}, like {@code blitSprite}; what reaches beyond it is drawn earlier by
     * {@link #overhang}. A sprite of the game is drawn whole. Nothing if the graphic is missing.
     */
    public static void blit(GuiGraphics g, Graphic graphic, int x, int y) {
        if (graphic != null) {
            canvas(g, graphic, x, y, graphic.sprite() != null ? Clip.NONE : Clip.box(graphic.boxWidth(), graphic.boxHeight()), 0, graphic.height());
        }
    }

    /** The rows of the place from {@code skip} on, at their place (the dark shield from below); of a sprite in its whole width. */
    public static void blitRows(GuiGraphics g, Graphic graphic, int x, int y, int skip, int rows) {
        if (graphic != null && rows > 0) {
            Clip clip = new Clip(0, skip, graphic.boxWidth(), skip + rows);
            canvas(g, graphic, x, y, graphic.sprite() != null ? new Clip(Clip.NONE.x0(), skip, Clip.NONE.x1(), skip + rows) : clip, 0, graphic.height());
        }
    }

    /**
     * What of a graphic reaches beyond its place at {@code (x, y)}, cut to {@code clip} (box coordinates): above, below, left and
     * right of the box. Drawn behind everything the code draws on the belt, so items, icons and numbers stay in front of it.
     */
    public static void overhang(GuiGraphics g, Graphic graphic, int x, int y, Clip clip) {
        if (graphic == null || !graphic.oversized()) {
            return;
        }
        int w = graphic.boxWidth();
        int h = graphic.boxHeight();
        int far = Clip.NONE.x1();
        int near = Clip.NONE.x0();
        canvas(g, graphic, x, y, clip.and(new Clip(near, near, far, 0)), 0, graphic.height());
        canvas(g, graphic, x, y, clip.and(new Clip(near, h, far, far)), 0, graphic.height());
        canvas(g, graphic, x, y, clip.and(new Clip(near, 0, 0, h)), 0, graphic.height());
        canvas(g, graphic, x, y, clip.and(new Clip(w, 0, far, h)), 0, graphic.height());
    }

    /**
     * A canvas (or one stage of an overlay of it) by its box, cut to {@code clip}; with {@code GuiGraphics.blit}, so it is batched like any
     * vanilla blit.
     *
     * @param stage   stage of an overlay (0 for a canvas), each {@code stageHeight} rows high
     */
    public static void canvas(GuiGraphics g, Graphic graphic, int boxX, int boxY, Clip clip, int stage, int stageHeight) {
        if (graphic == null) {
            return;
        }
        int u0 = Math.max(0, clip.x0() - graphic.x());
        int u1 = Math.min(graphic.width(), clip.x1() - graphic.x());
        int v0 = Math.max(0, clip.y0() - graphic.y());
        int v1 = Math.min(stageHeight, clip.y1() - graphic.y());
        if (u1 <= u0 || v1 <= v0) {
            return;
        }
        if (graphic.sprite() != null) {
            sprite(g, graphic, boxX + graphic.x() + u0, boxY + graphic.y() + v0, u0, v0, u1 - u0, v1 - v0);
            return;
        }
        g.blit(ScaledTexture.texture(graphic), boxX + graphic.x() + u0, boxY + graphic.y() + v0, u0, stage * stageHeight + v0, u1 - u0, v1 - v0, graphic.width(),
                graphic.height());
    }

    /** A part of a sprite of the GUI atlas stretched to the size of the graphic, multiplied with its tint. */
    private static void sprite(GuiGraphics g, Graphic graphic, int x, int y, int u, int v, int width, int height) {
        int tint = graphic.sprite().tint();
        boolean tinted = (tint & 0xFFFFFF) != 0xFFFFFF;
        if (tinted) {
            PartTint.setColor(g, (tint >> 16 & 255) / 255f, (tint >> 8 & 255) / 255f, (tint & 255) / 255f, 1f);
        }
        g.blitSprite(graphic.sprite().id(), graphic.width(), graphic.height(), u, v, x, y, width, height);
        if (tinted) {
            PartTint.setColor(g, 1f, 1f, 1f, 1f);
        }
    }

    /**
     * A canvas by its box with an own quad drawn at once, cut to {@code clip}; {@code mirrored}: flipped around the middle of the box
     * ({@code boxWidth} wide), as the right orb frame is the left one mirrored. Clip and box are in screen direction (after the mirror).
     */
    public static void quad(GuiGraphics g, Graphic graphic, int boxX, int boxY, int boxWidth, Clip clip, boolean mirrored) {
        quad(g, graphic, boxX, boxY, boxWidth, clip, mirrored, mirrored);
    }

    /**
     * What moves on a canvas ({@code theme.animations}; else it stands still), right after the canvas and cut like it. Blending must be on.
     *
     * @param mirrored the canvas is drawn mirrored: places and pictures are too
     * @param hidden   pictures that cannot be seen and are left out
     */
    public static void animations(GuiGraphics g, List<ThemeAnimation> animations, int boxX, int boxY, int boxWidth, Clip clip, boolean mirrored,
            Predicate<Graphic> hidden) {
        if (animations.isEmpty()) {
            return;
        }
        boolean running = HudscopeConfig.themeAnimations();
        long now = Util.getMillis();
        for (ThemeAnimation a : animations) {
            float alpha = a.alpha(now, running);
            Graphic picture = a.picture(now, running);
            if (alpha <= 0f || hidden.test(picture)) {
                continue;
            }
            RenderSystem.setShaderColor(1f, 1f, 1f, alpha);
            quad(g, picture, boxX, boxY, boxWidth, clip, mirrored, mirrored != a.mirror());
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** @param mirrored its place in the box; @param flipped the picture itself */
    private static void quad(GuiGraphics g, Graphic graphic, int boxX, int boxY, int boxWidth, Clip clip, boolean mirrored, boolean flipped) {
        if (graphic == null) {
            return;
        }
        int w = graphic.width();
        int h = graphic.height();
        // the canvas column at box column b: not mirrored b - x, mirrored boxWidth - 1 - x - b
        int left = mirrored ? boxWidth - graphic.x() - w : graphic.x();
        int c0 = Math.max(0, clip.x0() - left);
        int c1 = Math.min(w, clip.x1() - left);
        int v0 = Math.max(0, clip.y0() - graphic.y());
        int v1 = Math.min(h, clip.y1() - graphic.y());
        if (c1 <= c0 || v1 <= v0) {
            return;
        }
        int x0 = boxX + left + c0;
        int x1 = boxX + left + c1;
        int y0 = boxY + graphic.y() + v0;
        int y1 = boxY + graphic.y() + v1;
        // screen columns c0..c1 of the placed canvas; flipped they show the canvas columns w - c1 .. w - c0 backwards
        float uLeft = flipped ? (float) (w - c0) / w : (float) c0 / w;
        float uRight = flipped ? (float) (w - c1) / w : (float) c1 / w;
        float vTop = (float) v0 / h;
        float vBottom = (float) v1 / h;
        RenderSystem.setShaderTexture(0, ScaledTexture.texture(graphic));
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(m, x0, y0, 0f).setUv(uLeft, vTop);
        bb.addVertex(m, x0, y1, 0f).setUv(uLeft, vBottom);
        bb.addVertex(m, x1, y1, 0f).setUv(uRight, vBottom);
        bb.addVertex(m, x1, y0, 0f).setUv(uRight, vTop);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }
}
