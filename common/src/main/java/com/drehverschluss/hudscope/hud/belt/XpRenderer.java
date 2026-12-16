package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.XpDivider;
import com.drehverschluss.hudscope.config.XpMedallion;
import com.drehverschluss.hudscope.config.XpStyle;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.ThemeDraw;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.Theme;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

/**
 * The XP in the level medallion ({@code xp.style = MEDALLION}): a divider covers the XP groove of the belt, and the medallion shows
 * the progress as a ring (clockwise from the top) or as a fill from below. The pixels come from the PNG files, read once after
 * every resource reload, and go out as coloured rectangles in one draw call; so each ring pixel can appear by its angle and the
 * colours can be mixed with white for the feedback ({@link XpFlash}).
 */
public final class XpRenderer {
    private static final XpFlash FLASH = new XpFlash();
    /** The rectangles of ring and fill, per theme. */
    private static final Map<Theme, Graphics> GRAPHICS = new IdentityHashMap<>();

    private XpRenderer() {}

    static boolean inMedallion() {
        return HudscopeConfig.xpStyle() == XpStyle.MEDALLION;
    }

    /** The level stands on the green fill. */
    static boolean filled() {
        return inMedallion() && HudscopeConfig.xpMedallion() == XpMedallion.FILL;
    }

    /** Resources reloaded: the themes read the PNG files again, make the rectangles again before the next use. */
    public static void clearGraphics() {
        GRAPHICS.clear();
    }

    static void divider(GuiGraphics g, Layout l) {
        ThemeDraw.blit(g, ThemeManager.part(dividerPart(l)), l.dividerX(), l.dividerY());
    }

    /** Only stone with the flat belt: its groove is right below its upper edge, there is nothing to divide. */
    static ThemePart dividerPart(Layout l) {
        return !l.skillRow() ? ThemePart.XP_DIVIDER_PLAIN : HudscopeConfig.xpDivider() == XpDivider.ENGRAVED ? ThemePart.XP_DIVIDER_ENGRAVED
                : ThemePart.XP_DIVIDER_BRONZE;
    }

    /** Ring or fill, on top of the medallion and below the level. */
    static void medallion(GuiGraphics g, Layout l, HudState s) {
        Minecraft mc = Minecraft.getInstance();
        FLASH.update(s.xpLevel(), s.xpProgress(), Util.getMillis(), mc.player != null ? mc.player.tickCount : 0);
        Theme theme = ThemeManager.active();
        Graphics graphics = GRAPHICS.computeIfAbsent(theme, Graphics::load);
        float light = FLASH.light();
        float whole = FLASH.whole();
        g.drawManaged(() -> {
            if (whole > 0f) {
                progress(g, l, graphics, 1f, light, whole);
            }
            if (whole < 1f) {
                progress(g, l, graphics, Mth.clamp(s.xpProgress(), 0f, 1f), light, 1f);
            }
        });
    }

    private static void progress(GuiGraphics g, Layout l, Graphics graphics, float progress, float light, float alpha) {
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
        int x0 = r.x;
        int x1 = r.x + r.length;
        if (!ThemeManager.decorations()) {
            // cut to the place of the medallion
            x0 = Math.max(x0, 0);
            x1 = Math.min(x1, Layout.MEDALLION_SIZE);
            if (x1 <= x0 || r.y < 0 || r.y >= Layout.MEDALLION_SIZE) {
                return;
            }
        }
        int y = l.medallionY() + r.y;
        int color = light > 0f ? BeltStyle.mix(r.color, BeltStyle.XP_FLASH, light) : r.color;
        g.fill(l.medallionX() + x0, y, l.medallionX() + x1, y + 1, FastColor.ARGB32.color(Math.round(255 * alpha), color));
    }

    /**
     * Pixels of one colour in a row, relative to the place of the medallion (a larger picture reaches beyond it, with the offset of the
     * medallion).
     *
     * @param angle of a single pixel around the middle of the medallion in degrees, 0 = top, clockwise
     */
    private record Run(int x, int y, int length, int color, float angle) {}

    /** @param ring single pixels, sorted by their angle */
    private record Graphics(List<Run> ring, List<Run> fill, List<Run> fillTop) {
        static Graphics load(Theme theme) {
            List<Run> ring = read(theme.part(ThemePart.LEVEL_MEDALLION_RING), false);
            ring.sort(Comparator.comparingDouble(Run::angle));
            return new Graphics(ring, read(theme.part(ThemePart.LEVEL_MEDALLION_FILL), true), read(theme.part(ThemePart.LEVEL_MEDALLION_FILL_TOP), true));
        }

        /** All visible pixels of a medallion graphic (ARGB, read by the theme), in coordinates of its place; empty if the theme has none. */
        private static List<Run> read(Graphic graphic, boolean join) {
            List<Run> runs = new ArrayList<>();
            if (graphic == null || graphic.pixels() == null) {
                return runs;
            }
            int[] pixels = graphic.pixels();
            int w = graphic.width();
            for (int y = 0; y < graphic.height(); y++) {
                for (int x = 0; x < w; ) {
                    int start = x;
                    int color = pixels[y * w + x++];
                    while (join && x < w && pixels[y * w + x] == color) {
                        x++;
                    }
                    if (color >>> 24 != 0) {
                        int bx = start + graphic.x();
                        int by = y + graphic.y();
                        runs.add(new Run(bx, by, x - start, color, angle(bx, by)));
                    }
                }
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
