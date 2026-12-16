package com.drehverschluss.hudscope.hud.effect;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.MinimapSource;
import com.drehverschluss.hudscope.config.EffectFrame;
import com.drehverschluss.hudscope.config.EffectPosition;
import com.drehverschluss.hudscope.config.EffectTime;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.HudScale;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;

/**
 * Where the effects of one side are drawn, in HUD pixels: a block of 4 places per row (3 with frames), 72 px wide. Frames of a theme
 * that reach beyond their 24 x 24 place make every place (cell) and the block larger by that much, so no frame reaches into its
 * neighbour.
 * <ul>
 *     <li>Above the orb: from left to right, rows grow upwards. As many rows as start below the top of vanilla's subtitle, at least 2.</li>
 *     <li>Beside the orb: the first place is next to the orb, the rows fill outwards and grow upwards, at most 3. Without enough room
 *     the block is above the orb.</li>
 *     <li>In the upper corner of the screen: from the corner inwards, rows grow downwards. If a minimap is there, the block is beside it,
 *     or below it if the boss bars are in the way.</li>
 * </ul>
 *
 * @param x           left edge of the block
 * @param y           top of the first row
 * @param step        distance to the next row, negative: upwards
 * @param columns     places per row
 * @param rows        number of rows
 * @param rightToLeft the first place of a row is the right one
 */
public record EffectBlock(int x, int y, int step, int columns, int rows, boolean rightToLeft) {
    /** Vanilla draws the subtitle from here on, in GUI pixels below the middle of the screen. */
    private static final int SUBTITLE_TOP = 10;
    private static final int MIN_ROWS_ABOVE = 2;
    private static final int MAX_ROWS_BESIDE = 3;
    private static final int MAX_ROWS_FRAMED = 3;
    /** Rows above the left orb that the lifted chat leaves free. */
    private static final int CHAT_ROWS = 2;
    /** Middle of the blocks above the orbs, from the middle of the screen. */
    private static final int ABOVE_MIDDLE = Layout.EFFECTS_RIGHT_X + Layout.EFFECTS_WIDTH / 2;
    /** Inner end of the blocks beside the orbs: 4 px from the frame of the orb. */
    private static final int BESIDE_INNER = Layout.EFFECTS_BESIDE_END - Layout.EFFECTS_WIDTH;

    public static EffectBlock of(boolean left, HudScale scale) {
        int cx = scale.width() / 2;
        int h = scale.height();
        int pitch = rowPitch();
        int columns = framed() ? Layout.EFFECTS_PER_ROW_FRAMED : Layout.EFFECTS_PER_ROW;
        int rows = rows(left, scale);
        return switch (position(left, scale)) {
            case ABOVE_ORB -> new EffectBlock(cx + (left ? -ABOVE_MIDDLE : ABOVE_MIDDLE) - width() / 2, h - aboveUp(), -pitch, columns, rows, false);
            case BESIDE_ORB -> new EffectBlock(cx + (left ? -besideEnd(scale) : besideEnd(scale) - width()),
                    h - besideUp(), -pitch, columns, rows, left);
            case SCREEN_CORNER -> corner(left, scale, columns, rows);
        };
    }

    int capacity() {
        return columns * rows;
    }

    /** Distance of the places in a row: an icon of 18, a frame of 24 and what the frames of the theme reach beyond it. */
    static int pitch() {
        if (!framed()) {
            return Layout.EFFECTS_WIDTH / Layout.EFFECTS_PER_ROW;
        }
        Graphic.Edges e = frameEdges();
        return Layout.EFFECT_FRAME + e.left() + e.right();
    }

    /** Width of a block. */
    static int width() {
        return pitch() * (framed() ? Layout.EFFECTS_PER_ROW_FRAMED : Layout.EFFECTS_PER_ROW);
    }

    /** From the corner of a place to its icon. */
    static int insetX() {
        return framed() ? Layout.EFFECT_FRAME_INSET + frameEdges().left() : 0;
    }

    static int insetY() {
        return framed() ? Layout.EFFECT_FRAME_INSET + frameEdges().up() : 0;
    }

    /** How far the frames reach beyond their place (both graphics); nothing without frames or decorations. */
    static Graphic.Edges frameEdges() {
        return framed() ? ThemeManager.edges(ThemePart.EFFECT_FRAME).max(ThemeManager.edges(ThemePart.EFFECT_FRAME_TINT)) : Graphic.Edges.NONE;
    }

    int x(int place) {
        int column = place % columns;
        return x + (rightToLeft ? columns - 1 - column : column) * pitch();
    }

    int y(int place) {
        return y + place / columns * step;
    }

    // ------------------------------------------------------------------------------------------------ chat

    /** What the chat must not cover, from the bottom edge: the left orb and the effects next to it or two rows above it. */
    public static int chatUp(HudScale scale) {
        return switch (position(true, scale)) {
            case ABOVE_ORB -> aboveUp() + (CHAT_ROWS - 1) * rowPitch();
            case BESIDE_ORB -> Math.max(Layout.orbTopUp(), besideUp() + (rows(true, scale) - 1) * rowPitch());
            case SCREEN_CORNER -> Layout.orbTopUp();
        };
    }

    /** Left end of it, from the middle of the screen. */
    public static int chatLeft(HudScale scale) {
        return position(true, scale) == EffectPosition.BESIDE_ORB ? -besideEnd(scale) : Layout.ORB_RING_LEFT;
    }

    // ------------------------------------------------------------------------------------------------ measures

    static boolean framed() {
        return HudscopeConfig.effectFrame() == EffectFrame.COLORED;
    }

    private static EffectPosition position(boolean left, HudScale scale) {
        EffectPosition position = left ? HudscopeConfig.goodEffectsPosition() : HudscopeConfig.badEffectsPosition();
        // one more pixel for the outline of the times; 624 HUD px with blocks of 72
        boolean noRoom = scale.width() / 2 < BESIDE_INNER + width() + 1;
        return position == EffectPosition.BESIDE_ORB && noRoom ? EffectPosition.ABOVE_ORB : position;
    }

    private static int rows(boolean left, HudScale scale) {
        int max = framed() ? Math.min(MAX_ROWS_FRAMED, HudscopeConfig.maxEffectRows()) : HudscopeConfig.maxEffectRows();
        int fitting = switch (position(left, scale)) {
            case ABOVE_ORB -> {
                double room = scale.height() / 2.0 - SUBTITLE_TOP * scale.gui() / scale.hud();
                yield Math.max(MIN_ROWS_ABOVE, 1 + (int) Math.floor((room - aboveUp()) / rowPitch()));
            }
            case BESIDE_ORB -> MAX_ROWS_BESIDE;
            // the upper half of the screen
            case SCREEN_CORNER -> Math.max(1, (scale.height() / 2 - Layout.EFFECTS_CORNER_MARGIN) / rowPitch());
        };
        return Math.min(max, fitting);
    }

    /** Height of an effect with its time (with frames: the frame and what it reaches above and below its place). */
    private static int height() {
        Graphic.Edges e = frameEdges();
        int size = framed() ? Layout.EFFECT_FRAME + e.up() + e.down() : Layout.EFFECT_ICON;
        EffectTime time = HudscopeConfig.effectTime();
        if (time == EffectTime.TEXT) {
            return size + (framed() ? Layout.EFFECT_TEXT_HEIGHT : Layout.EFFECT_TEXT_HEIGHT + 1);
        }
        return time == EffectTime.BAR && !framed() ? size + Layout.EFFECT_BAR_HEIGHT + 2 : size;
    }

    private static int rowPitch() {
        return height() + (HudscopeConfig.effectTime() == EffectTime.NONE || HudscopeConfig.effectTime() == EffectTime.BAR && framed() ? 2 : 1);
    }

    /** Top of the lowest row above the orb, from the bottom edge. */
    private static int aboveUp() {
        return Layout.effectsBottomUp() + height();
    }

    /** Outer end of the block beside an orb, from the middle: 4 px from the frame, further out with the decorations of a theme. */
    private static int besideEnd(HudScale scale) {
        int end = BESIDE_INNER + width();
        return end + Layout.besideShift(scale.width(), end);
    }

    private static int besideUp() {
        return Layout.EFFECTS_BESIDE_BOTTOM_UP + height();
    }

    private static EffectBlock corner(boolean left, HudScale scale, int columns, int rows) {
        int margin = Layout.EFFECTS_CORNER_MARGIN;
        int width = width();
        int pitch = rowPitch();
        int x = left ? margin : scale.width() - margin - width;
        EffectBlock atEdge = new EffectBlock(x, margin, pitch, columns, rows, !left);
        MinimapSource.Area map = HudSources.minimap().read();
        if (map == null) {
            return atEdge;
        }
        double pixel = scale.hud();
        int mapLeft = (int) Math.floor(map.x() / pixel);
        int mapRight = (int) Math.ceil((map.x() + map.width()) / pixel);
        if (mapLeft >= x + width || mapRight <= x || map.y() / pixel >= margin + rows * pitch) {
            return atEdge;
        }
        // beside the map, but not over the boss bars
        int gap = Layout.EFFECTS_MINIMAP_GAP;
        int bossBars = (int) Math.ceil(Layout.BOSS_BAR_HALF_WIDTH * scale.gui() / pixel);
        int cx = scale.width() / 2;
        int beside = left ? Math.min(mapRight + gap, cx - bossBars - width) : Math.max(mapLeft - gap - width, cx + bossBars);
        int covered = left ? mapRight - beside : beside + width - mapLeft;
        // below the map and its labels, above the orb
        int below = (int) Math.ceil((map.y() + map.height() + Layout.MINIMAP_LABELS) / pixel);
        int rowsBelow = Math.min(rows, (scale.height() - Layout.orbTopUp() - gap - below) / pitch);
        return covered > Layout.EFFECTS_MINIMAP_OVERLAP && rowsBelow > 0
                ? new EffectBlock(x, below, pitch, columns, rowsBelow, !left)
                : new EffectBlock(beside, margin, pitch, columns, rows, !left);
    }
}
