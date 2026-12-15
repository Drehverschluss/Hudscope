package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.XpDivider;
import com.drehverschluss.hudscope.config.XpMedallion;
import com.drehverschluss.hudscope.config.XpStyle;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.state.HudState;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * The XP in the level medallion ({@code xp.style = MEDALLION}): a divider covers the XP groove of the belt, and the medallion shows
 * the progress as a ring (clockwise from the top) or as a fill from below. The pixels come from the PNG files, read once after
 * every resource reload, and go out as coloured rectangles in one draw call; so each ring pixel can appear by its angle and the
 * colours can be mixed with white for the feedback ({@link XpFlash}).
 */
public final class XpRenderer {
    private static final ResourceLocation DIVIDER_BRONZE = BeltRenderer.texture("xp_divider_bronze");
    private static final ResourceLocation DIVIDER_ENGRAVED = BeltRenderer.texture("xp_divider_engraved");
    /** Only stone: the groove of the flat belt is right below its upper edge, there is nothing to divide. */
    private static final ResourceLocation DIVIDER_PLAIN = BeltRenderer.texture("xp_divider_plain");

    private static final XpFlash FLASH = new XpFlash();
    private static Graphics graphics;

    private XpRenderer() {}

    static boolean inMedallion() {
        return HudscopeConfig.xpStyle() == XpStyle.MEDALLION;
    }

    /** The level stands on the green fill. */
    static boolean filled() {
        return inMedallion() && HudscopeConfig.xpMedallion() == XpMedallion.FILL;
    }

    /** Resources reloaded: read the PNG files again before the next use. */
    public static void clearGraphics() {
        graphics = null;
    }

    static void divider(GuiGraphics g, Layout l) {
        ResourceLocation texture = !l.skillRow() ? DIVIDER_PLAIN : HudscopeConfig.xpDivider() == XpDivider.ENGRAVED ? DIVIDER_ENGRAVED : DIVIDER_BRONZE;
        BeltRenderer.blitTexture(g, texture, l.dividerX(), l.dividerY(), Layout.DIVIDER_WIDTH, Layout.DIVIDER_HEIGHT);
    }

    /** Ring or fill, on top of the medallion and below the level. */
    static void medallion(GuiGraphics g, Layout l, HudState s) {
        Minecraft mc = Minecraft.getInstance();
        FLASH.update(s.xpLevel(), s.xpProgress(), Util.getMillis(), mc.player != null ? mc.player.tickCount : 0);
        if (graphics == null) {
            graphics = Graphics.load();
        }
        float light = FLASH.light();
        float whole = FLASH.whole();
        g.drawManaged(() -> {
            if (whole > 0f) {
                progress(g, l, 1f, light, whole);
            }
            if (whole < 1f) {
                progress(g, l, Mth.clamp(s.xpProgress(), 0f, 1f), light, 1f);
            }
        });
    }

    private static void progress(GuiGraphics g, Layout l, float progress, float light, float alpha) {
        if (filled()) {
            int rows = Math.round(Layout.MEDALLION_FILL_ROWS * progress);
            int top = Layout.MEDALLION_FILL_END - rows;
            if (rows > 0) {
                for (Run r : graphics.fill) {
                    if (r.y > top) {
                        run(g, l, r, light, alpha);
                    }
                }
                for (Run r : graphics.fillTop) {
                    if (r.y == top) {
                        run(g, l, r, light, alpha);
                    }
                }
            }
        } else {
            for (Run r : graphics.ring) {
                if (r.angle >= 360f * progress) {
                    break;
                }
                run(g, l, r, light, alpha);
            }
        }
    }

    private static void run(GuiGraphics g, Layout l, Run r, float light, float alpha) {
        int x = l.medallionX() + r.x;
        int y = l.medallionY() + r.y;
        int color = light > 0f ? BeltStyle.mix(r.color, BeltStyle.XP_FLASH, light) : r.color;
        g.fill(x, y, x + r.length, y + 1, FastColor.ARGB32.color(Math.round(255 * alpha), color));
    }

    /**
     * Pixels of one colour in a row, relative to the medallion.
     *
     * @param angle of a single pixel around the middle of the medallion in degrees, 0 = top, clockwise
     */
    private record Run(int x, int y, int length, int color, float angle) {}

    /** @param ring single pixels, sorted by their angle */
    private record Graphics(List<Run> ring, List<Run> fill, List<Run> fillTop) {
        static Graphics load() {
            List<Run> ring = read("level_medallion_ring", false);
            ring.sort(Comparator.comparingDouble(Run::angle));
            return new Graphics(ring, read("level_medallion_fill", true), read("level_medallion_fill_top", true));
        }

        /** All visible pixels of a medallion graphic; empty if it cannot be read. */
        private static List<Run> read(String name, boolean join) {
            List<Run> runs = new ArrayList<>();
            ResourceLocation file = BeltRenderer.sprite(name).withPath(path -> "textures/gui/sprites/" + path + ".png");
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(file); NativeImage image = NativeImage.read(in)) {
                int width = Math.min(image.getWidth(), Layout.MEDALLION_SIZE);
                for (int y = 0; y < Math.min(image.getHeight(), Layout.MEDALLION_SIZE); y++) {
                    for (int x = 0; x < width; ) {
                        int start = x;
                        int color = image.getPixelRGBA(x++, y);
                        while (join && x < width && image.getPixelRGBA(x, y) == color) {
                            x++;
                        }
                        if (FastColor.ABGR32.alpha(color) != 0) {
                            // swaps red and blue, so it works in both directions
                            runs.add(new Run(start, y, x - start, FastColor.ABGR32.fromArgb32(color), angle(start, y)));
                        }
                    }
                }
            } catch (IOException e) {
                Constants.LOG.warn("Hudscope: cannot read {}, the medallion does not show the XP", file, e);
            }
            return runs;
        }

        private static float angle(int x, int y) {
            float middle = Layout.MEDALLION_SIZE / 2f;
            double degrees = Math.toDegrees(Math.atan2(x + 0.5f - middle, middle - y - 0.5f));
            return (float) (degrees < 0 ? degrees + 360 : degrees);
        }
    }
}
