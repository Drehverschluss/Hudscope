package com.drehverschluss.hudscope.hud.effect;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.MinimapSource;
import com.drehverschluss.hudscope.config.EffectFrame;
import com.drehverschluss.hudscope.config.EffectPosition;
import com.drehverschluss.hudscope.config.EffectTime;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.HudScale;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.layout.HudAnchor;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.Placement;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;

/**
 * Where the effects of one side are drawn, in HUD pixels: a block of 4 places per row (3 with frames), 72 px wide. Frames of a theme
 * that reach beyond their 24 x 24 place make every place (cell) and the block larger by that much, so no frame reaches into its
 * neighbour.
 * The block of a side hangs on its orb (layout parts {@code goodEffects}, {@code badEffects}), wherever the orb is:
 * <ul>
 *     <li>Above the orb: from left to right, rows grow upwards. As many rows as start below the top of vanilla's subtitle, at least 2.</li>
 *     <li>Beside the orb: the first place is next to the orb, the rows fill outwards and grow upwards, at most 3. An orb on the belt has
 *     the block on its outer side, a detached orb on the side with more room to the edge of the screen. Without room the block is above
 *     the orb.</li>
 *     <li>In the upper corner of the screen: from the corner inwards, rows grow downwards. If a minimap is there, the block is beside it,
 *     or below it if the boss bars are in the way.</li>
 *     <li>Free (an anchor of its own in the layout): at that screen anchor, growing away from it (from a lower anchor upwards, from a
 *     right one from right to left); at an upper corner it makes room for the minimap like in the corner.</li>
 * </ul>
 * Attached, {@code x}/{@code y} of the layout move the block from where its position puts it. In creative the block stays where the orb
 * would be. A hidden block shows nothing.
 *
 * @param x           left edge of the block
 * @param y           top of the first row
 * @param step        distance to the next row, negative: upwards
 * @param columns     places per row
 * @param rows        number of rows
 * @param rightToLeft the first place of a row is the right one
 * @param aboveOrb    above its orb (the chat leaves two rows of it free)
 */
public record EffectBlock(int x, int y, int step, int columns, int rows, boolean rightToLeft, boolean aboveOrb) {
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
    /** From the middle pixel of an orb to the inner end of a block beside it (on both sides). */
    private static final int BESIDE_GAP = BESIDE_INNER + Layout.ORB_LEFT_X;

    /** The block of a side in this frame; null: hidden in the layout (the layout editor draws a hidden one faded). */
    public static EffectBlock of(boolean left, HudScale scale, Layout l) {
        HudPart part = left ? HudPart.GOOD_EFFECTS : HudPart.BAD_EFFECTS;
        Placement p = HudLayout.placement(part);
        if (!HudLayout.drawn(part)) {
            return null;
        }
        if (!p.attached()) {
            return free(left, scale, p, columnsPerRow());
        }
        EffectBlock block = attached(left, scale, l, position(left));
        return p.x() == 0 && p.y() == 0 ? block : block.moved(p.x(), p.y(), scale);
    }

    /** The place of the block attached beside its orb without deviation: where the layout editor attaches it again. */
    public static HudLayout.Rect home(boolean left, HudScale scale, Layout l) {
        return attached(left, scale, l, EffectPosition.BESIDE_ORB).reserved();
    }

    private static int columnsPerRow() {
        return framed() ? Layout.EFFECTS_PER_ROW_FRAMED : Layout.EFFECTS_PER_ROW;
    }

    /** Attached to its orb at this position, without the deviation of the layout. */
    private static EffectBlock attached(boolean left, HudScale scale, Layout l, EffectPosition position) {
        int pitch = rowPitch();
        int columns = columnsPerRow();
        HudLayout.Rect orb = l.parts().place(left ? HudPart.LEFT_ORB : HudPart.RIGHT_ORB);
        int center = orb.x() + Layout.ORB_CENTER;
        return switch (position) {
            case BESIDE_ORB -> beside(left, scale, orb, center, columns, pitch);
            case SCREEN_CORNER -> corner(left, scale, columns, rows(EffectPosition.SCREEN_CORNER, scale, 0), left ? Layout.EFFECTS_CORNER_MARGIN
                    : scale.width() - Layout.EFFECTS_CORNER_MARGIN - width(), Layout.EFFECTS_CORNER_MARGIN);
            default -> above(left, scale, orb, center, columns, pitch);
        };
    }

    private static EffectBlock above(boolean left, HudScale scale, HudLayout.Rect orb, int center, int columns, int pitch) {
        int x = center + (left ? -ABOVE_MIDDLE - Layout.ORB_LEFT_X : ABOVE_MIDDLE - Layout.ORB_RIGHT_X) - width() / 2;
        int y = orb.bottom() - aboveUp();
        return new EffectBlock(x, y, -pitch, columns, rows(EffectPosition.ABOVE_ORB, scale, y), false, true);
    }

    /**
     * Beside the orb, {@link #BESIDE_GAP} from its middle pixel, moved outwards for the decorations of the frame as far as there is room.
     * On the belt the outer side; detached the side with more room. Without room: above the orb.
     */
    private static EffectBlock beside(boolean left, HudScale scale, HudLayout.Rect orb, int center, int columns, int pitch) {
        int width = width();
        int leftX = center - BESIDE_GAP - width;
        int rightX = center + 1 + BESIDE_GAP;
        // like before: room to the edge, with the right edge of the screen mirrored to the left one (an odd width loses its last column)
        int leftRoom = leftX - 1;
        int rightRoom = 2 * (scale.width() / 2) - (rightX + width) - 1;
        boolean toLeft;
        if (HudLayout.inBeltGroup(left ? HudPart.LEFT_ORB : HudPart.RIGHT_ORB)) {
            toLeft = left;
        } else {
            toLeft = leftRoom != rightRoom ? leftRoom > rightRoom : left;
        }
        int room = toLeft ? leftRoom : rightRoom;
        if (room < 0) {
            return above(left, scale, orb, center, columns, pitch);
        }
        int shift = Math.max(0, Math.min(ThemeManager.orbEdges().left(), room));
        int x = toLeft ? leftX - shift : rightX + shift;
        return new EffectBlock(x, orb.bottom() - besideUp(), -pitch, columns, rows(EffectPosition.BESIDE_ORB, scale, 0), toLeft, false);
    }

    /** At its own screen anchor, growing away from it. */
    private static EffectBlock free(boolean left, HudScale scale, Placement p, int columns) {
        int pitch = rowPitch();
        int rows = rows(EffectPosition.FREE, scale, 0);
        int w = width();
        int h = rows * pitch;
        HudLayout.Rect r = HudLayout.onScreen(new HudLayout.Rect(p.anchor().resolveX(scale.width(), w, p.x()), p.anchor().resolveY(scale.height(), h, p.y()),
                w, h), scale.width(), scale.height());
        boolean rightToLeft = p.anchor().atRight();
        if (p.anchor().atTop() && p.anchor() != HudAnchor.TOP_CENTER) {
            return corner(!rightToLeft, scale, columns, rows, r.x(), r.y());
        }
        return p.anchor().atBottom() ? new EffectBlock(r.x(), r.bottom() - pitch, -pitch, columns, rows, rightToLeft, false)
                : new EffectBlock(r.x(), r.y(), pitch, columns, rows, rightToLeft, false);
    }

    /** Size of a free block (width, height of all its rows) with the effect settings in effect: for the layout editor. */
    public static HudLayout.Rect freeSize(HudScale scale) {
        return new HudLayout.Rect(0, 0, width(), rows(EffectPosition.FREE, scale, 0) * rowPitch());
    }

    /** Moved by the deviation of the layout, kept on the screen. */
    private EffectBlock moved(int dx, int dy, HudScale scale) {
        HudLayout.Rect r = reserved();
        HudLayout.Rect on = HudLayout.onScreen(r.moved(dx, dy), scale.width(), scale.height());
        return new EffectBlock(x + on.x() - r.x(), y + on.y() - r.y(), step, columns, rows, rightToLeft, aboveOrb);
    }

    /** What the block reserves: all its rows, also the empty ones. */
    public HudLayout.Rect reserved() {
        int pitch = Math.abs(step);
        int top = step < 0 ? y - (rows - 1) * pitch : y;
        return new HudLayout.Rect(x, top, width(), rows * pitch);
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

    /** What the chat must not cover of this block, top from the bottom edge of the screen: two rows above the orb, else the whole block. */
    public int chatTop() {
        HudLayout.Rect r = reserved();
        return aboveOrb ? r.bottom() - CHAT_ROWS * Math.abs(step) : r.y();
    }

    // ------------------------------------------------------------------------------------------------ measures

    static boolean framed() {
        return HudscopeConfig.effectFrame() == EffectFrame.COLORED;
    }

    /** The preset of a side (FREE: detached in the layout). */
    private static EffectPosition position(boolean left) {
        return left ? HudscopeConfig.goodEffectsPosition() : HudscopeConfig.badEffectsPosition();
    }

    /** @param firstRow top of the first row above an orb (for the room below the subtitle) */
    private static int rows(EffectPosition position, HudScale scale, int firstRow) {
        int max = framed() ? Math.min(MAX_ROWS_FRAMED, HudscopeConfig.maxEffectRows()) : HudscopeConfig.maxEffectRows();
        int fitting = switch (position) {
            case ABOVE_ORB -> {
                // the rows that start below the top of the subtitle
                double room = firstRow - scale.height() / 2.0 - SUBTITLE_TOP * scale.gui() / scale.hud();
                yield Math.max(MIN_ROWS_ABOVE, 1 + (int) Math.floor(room / rowPitch()));
            }
            case BESIDE_ORB -> MAX_ROWS_BESIDE;
            // the upper half of the screen
            case SCREEN_CORNER, FREE -> Math.max(1, (scale.height() / 2 - Layout.EFFECTS_CORNER_MARGIN) / rowPitch());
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

    private static int besideUp() {
        return Layout.EFFECTS_BESIDE_BOTTOM_UP + height();
    }

    /**
     * In an upper corner, at {@code x, top}, rows growing downwards. If a minimap is there, the block is beside it, or below it if the
     * boss bars are in the way.
     */
    private static EffectBlock corner(boolean left, HudScale scale, int columns, int rows, int x, int top) {
        int width = width();
        int pitch = rowPitch();
        EffectBlock atEdge = new EffectBlock(x, top, pitch, columns, rows, !left, false);
        MinimapSource.Area map = HudSources.minimap().read();
        if (map == null) {
            return atEdge;
        }
        double pixel = scale.hud();
        int mapLeft = (int) Math.floor(map.x() / pixel);
        int mapRight = (int) Math.ceil((map.x() + map.width()) / pixel);
        if (mapLeft >= x + width || mapRight <= x || map.y() / pixel >= top + rows * pitch) {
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
                ? new EffectBlock(x, below, pitch, columns, rowsBelow, !left, false)
                : new EffectBlock(beside, top, pitch, columns, rows, !left, false);
    }
}
