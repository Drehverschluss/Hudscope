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
import com.drehverschluss.hudscope.layout.PartPose;
import com.drehverschluss.hudscope.layout.Placement;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import net.minecraft.util.Mth;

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
 * <p>
 * A block has a size ({@code HudLayout.scale}: with the one of its orb while attached). It is computed in its own pixels, in which the screen
 * is larger or smaller and may begin elsewhere ({@link Space}); so it counts with the room there really is. Without sizes these are the
 * HUD pixels.
 *
 * @param x           left edge of the block
 * @param y           top of the first row
 * @param step        distance to the next row, negative: upwards
 * @param columns     places per row
 * @param rows        number of rows
 * @param rightToLeft the first place of a row is the right one
 * @param aboveOrb    above its orb (the chat leaves two rows of it free)
 */
public record EffectBlock(int x, int y, int step, int columns, int rows, boolean rightToLeft, boolean aboveOrb, Space space) {
    /**
     * The screen in the pixels of the block.
     *
     * @param x     real HUD pixel of the block pixel 0, on a whole screen pixel
     * @param y     the same for the rows
     * @param scale HUD pixels per block pixel
     */
    public record Space(double x, double y, double scale, int left, int top, int right, int bottom) {
        static Space of(HudScale screen, double x, double y, double scale) {
            if (scale == 1 && x == 0 && y == 0) {
                return new Space(0, 0, 1, 0, 0, screen.width(), screen.height());
            }
            double startX = Math.rint(x * screen.hud()) / screen.hud();
            double startY = Math.rint(y * screen.hud()) / screen.hud();
            return new Space(startX, startY, scale, Mth.ceil(-startX / scale - TINY), Mth.ceil(-startY / scale - TINY),
                    Mth.floor((screen.width() - startX) / scale + TINY), Mth.floor((screen.height() - startY) / scale + TINY));
        }

        boolean plain() {
            return scale == 1 && x == 0 && y == 0;
        }

        /** A rectangle of the block in real HUD pixels. */
        HudLayout.Rect real(int px, int py, int w, int h) {
            if (plain()) {
                return new HudLayout.Rect(px, py, w, h);
            }
            int l = Mth.floor(x + px * scale + TINY);
            int t = Mth.floor(y + py * scale + TINY);
            return new HudLayout.Rect(l, t, Mth.ceil(x + (px + w) * scale - TINY) - l, Mth.ceil(y + (py + h) * scale - TINY) - t);
        }

        private static int kept(int position, int size, int from, int to) {
            return size >= to - from ? from : Mth.clamp(position, from, to - size);
        }
    }

    private static final double TINY = 1e-6;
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
            return free(left, scale, p, columnsPerRow(), l.parts().scale(part));
        }
        EffectBlock block = attached(left, scale, l, position(left));
        // the deviation is in pixels of the orb
        double pixel = l.parts().scale(part.parent()) / l.parts().scale(part);
        return p.x() == 0 && p.y() == 0 ? block : block.moved((int) Math.round(p.x() * pixel), (int) Math.round(p.y() * pixel));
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
        HudLayout parts = l.parts();
        HudPart orbPart = left ? HudPart.LEFT_ORB : HudPart.RIGHT_ORB;
        double size = parts.scale(left ? HudPart.GOOD_EFFECTS : HudPart.BAD_EFFECTS);
        // pixels of the block per pixel of the orb
        double k = parts.scale(orbPart) / size;
        if (position == EffectPosition.SCREEN_CORNER) {
            Space space = Space.of(scale, 0, 0, size);
            return corner(left, scale, space, columnsPerRow(), rows(EffectPosition.SCREEN_CORNER, scale, space, 0), left ? Layout.EFFECTS_CORNER_MARGIN
                    : space.right - Layout.EFFECTS_CORNER_MARGIN - width(), Layout.EFFECTS_CORNER_MARGIN, k);
        }
        HudLayout.Rect orb = parts.plain(orbPart);
        Space space = Space.of(scale, 0, 0, 1);
        if (parts.sized()) {
            // the corner of the orb is the same pixel for the block and for the drawing of the orb
            PartPose pose = parts.poses().get(orbPart);
            space = Space.of(scale, pose.x() - orb.x() * size, pose.y() - orb.y() * size, size);
            orb = new HudLayout.Rect(orb.x(), orb.y(), (int) Math.round(orb.w() * k), (int) Math.round(orb.h() * k));
        }
        EffectBlock block = position == EffectPosition.BESIDE_ORB ? beside(left, scale, space, orb, k) : above(left, scale, space, orb, k);
        return parts.sized() ? block.moved(0, 0) : block;
    }

    private static int scaled(int length, double k) {
        return k == 1 ? length : (int) Math.round(length * k);
    }

    /** @param k pixels of the block per pixel of the orb */
    private static EffectBlock above(boolean left, HudScale scale, Space space, HudLayout.Rect orb, double k) {
        int center = orb.x() + scaled(Layout.ORB_CENTER, k);
        int x = center + (left ? -ABOVE_MIDDLE - Layout.ORB_LEFT_X : ABOVE_MIDDLE - Layout.ORB_RIGHT_X) - width() / 2;
        int y = orb.bottom() - scaled(Layout.effectsBottomUp(), k) - height();
        return new EffectBlock(x, y, -rowPitch(), columnsPerRow(), rows(EffectPosition.ABOVE_ORB, scale, space, y), false, true, space);
    }

    /**
     * Beside the orb, {@link #BESIDE_GAP} from its middle pixel, moved outwards for the decorations of the frame as far as there is room.
     * On the belt the outer side; detached the side with more room. Without room: above the orb.
     */
    private static EffectBlock beside(boolean left, HudScale scale, Space space, HudLayout.Rect orb, double k) {
        int width = width();
        int center = orb.x() + scaled(Layout.ORB_CENTER, k);
        int gap = scaled(BESIDE_GAP, k);
        int leftX = center - gap - width;
        int rightX = center + 1 + gap;
        // like before: room to the edge, with the right edge of the screen mirrored to the left one (an odd width loses its last column)
        int leftRoom = leftX - space.left - 1;
        int rightRoom = space.left + 2 * ((space.right - space.left) / 2) - (rightX + width) - 1;
        boolean toLeft;
        if (HudLayout.inBeltGroup(left ? HudPart.LEFT_ORB : HudPart.RIGHT_ORB)) {
            toLeft = left;
        } else {
            toLeft = leftRoom != rightRoom ? leftRoom > rightRoom : left;
        }
        int room = toLeft ? leftRoom : rightRoom;
        if (room < 0) {
            return above(left, scale, space, orb, k);
        }
        int shift = Math.max(0, Math.min(scaled(ThemeManager.orbEdges().left(), k), room));
        int x = toLeft ? leftX - shift : rightX + shift;
        return new EffectBlock(x, orb.bottom() - besideUp(), -rowPitch(), columnsPerRow(), rows(EffectPosition.BESIDE_ORB, scale, space, 0), toLeft, false, space);
    }

    /** At its own screen anchor, growing away from it. */
    private static EffectBlock free(boolean left, HudScale scale, Placement p, int columns, double size) {
        int pitch = rowPitch();
        HudLayout.Rect real = freeSize(scale, size);
        int w = real.w();
        int h = real.h();
        HudLayout.Rect r = HudLayout.onScreen(new HudLayout.Rect(p.anchor().resolveX(scale.width(), w, p.x()), p.anchor().resolveY(scale.height(), h, p.y()),
                w, h), scale.width(), scale.height());
        boolean rightToLeft = p.anchor().atRight();
        int x = (int) Math.round(r.x() / size);
        int y = (int) Math.round(r.y() / size);
        Space space = Space.of(scale, r.x() - x * size, r.y() - y * size, size);
        int rows = rows(EffectPosition.FREE, scale, space, 0);
        if (p.anchor().atTop() && p.anchor() != HudAnchor.TOP_CENTER) {
            return corner(!rightToLeft, scale, space, columns, rows, x, y, 1 / size);
        }
        return p.anchor().atBottom() ? new EffectBlock(x, y + (rows - 1) * pitch, -pitch, columns, rows, rightToLeft, false, space)
                : new EffectBlock(x, y, pitch, columns, rows, rightToLeft, false, space);
    }

    /** Real size of a free block (width, height of all its rows) of this size with the effect settings in effect: also for the layout editor. */
    public static HudLayout.Rect freeSize(HudScale scale, double size) {
        Space space = Space.of(scale, 0, 0, size);
        return space.real(0, 0, width(), rows(EffectPosition.FREE, scale, space, 0) * rowPitch());
    }

    /** Moved by pixels of the block, kept on the screen. */
    private EffectBlock moved(int dx, int dy) {
        int top = top();
        int toX = Space.kept(x + dx, width(), space.left, space.right);
        int toTop = Space.kept(top + dy, rows * Math.abs(step), space.top, space.bottom);
        return new EffectBlock(toX, y + toTop - top, step, columns, rows, rightToLeft, aboveOrb, space);
    }

    /** Top of the highest row, in pixels of the block. */
    private int top() {
        return step < 0 ? y - (rows - 1) * Math.abs(step) : y;
    }

    /** What the block really reserves, in HUD pixels: all its rows, also the empty ones. */
    public HudLayout.Rect reserved() {
        return space.real(x, top(), width(), rows * Math.abs(step));
    }

    /** The point (share of its width and height) that stays where it is while the block grows: where it hangs on its orb, or its screen anchor. */
    public double[] pivot(boolean left) {
        Placement p = HudLayout.placement(left ? HudPart.GOOD_EFFECTS : HudPart.BAD_EFFECTS);
        if (!p.attached()) {
            return new double[] {p.anchor().shareX(), p.anchor().shareY()};
        }
        return new double[] {aboveOrb ? 0.5 : rightToLeft ? 1 : 0, step < 0 ? 1 : 0};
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
        return aboveOrb ? space.real(x, top() + (rows - CHAT_ROWS) * Math.abs(step), 1, 1).y() : reserved().y();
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
    private static int rows(EffectPosition position, HudScale scale, Space space, int firstRow) {
        int max = framed() ? Math.min(MAX_ROWS_FRAMED, HudscopeConfig.maxEffectRows()) : HudscopeConfig.maxEffectRows();
        int fitting = switch (position) {
            case ABOVE_ORB -> {
                // the rows that start below the top of the subtitle
                double room = (firstRow * space.scale + space.y - scale.height() / 2.0 - SUBTITLE_TOP * scale.gui() / scale.hud()) / space.scale;
                yield Math.max(MIN_ROWS_ABOVE, 1 + (int) Math.floor(room / rowPitch()));
            }
            case BESIDE_ORB -> MAX_ROWS_BESIDE;
            // the upper half of the screen
            case SCREEN_CORNER, FREE -> Math.max(1, ((int) (scale.height() / 2 / space.scale) - Layout.EFFECTS_CORNER_MARGIN) / rowPitch());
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

    private static int besideUp() {
        return Layout.EFFECTS_BESIDE_BOTTOM_UP + height();
    }

    /**
     * In an upper corner, at {@code x, top}, rows growing downwards. If a minimap is there, the block is beside it, or below it if the
     * boss bars are in the way.
     *
     * @param k pixels of the block per pixel of the orbs
     */
    private static EffectBlock corner(boolean left, HudScale scale, Space space, int columns, int rows, int x, int top, double k) {
        int width = width();
        int pitch = rowPitch();
        EffectBlock atEdge = new EffectBlock(x, top, pitch, columns, rows, !left, false, space);
        MinimapSource.Area map = HudSources.minimap().read();
        if (map == null) {
            return atEdge;
        }
        // screen pixels per pixel of the block, and where its first one is
        double pixel = scale.hud() * space.scale;
        double startX = space.x / space.scale;
        double startY = space.y / space.scale;
        int mapLeft = (int) Math.floor(map.x() / pixel - startX);
        int mapRight = (int) Math.ceil((map.x() + map.width()) / pixel - startX);
        if (mapLeft >= x + width || mapRight <= x || map.y() / pixel - startY >= top + rows * pitch) {
            return atEdge;
        }
        // beside the map, but not over the boss bars
        int gap = Layout.EFFECTS_MINIMAP_GAP;
        int bossBars = (int) Math.ceil(Layout.BOSS_BAR_HALF_WIDTH * scale.gui() / pixel);
        int cx = (space.left + space.right) / 2;
        int beside = left ? Math.min(mapRight + gap, cx - bossBars - width) : Math.max(mapLeft - gap - width, cx + bossBars);
        int covered = left ? mapRight - beside : beside + width - mapLeft;
        // below the map and its labels, above the orb
        int below = (int) Math.ceil((map.y() + map.height() + Layout.MINIMAP_LABELS) / pixel - startY);
        int rowsBelow = Math.min(rows, (space.bottom - scaled(Layout.orbTopUp(), k) - gap - below) / pitch);
        return covered > Layout.EFFECTS_MINIMAP_OVERLAP && rowsBelow > 0
                ? new EffectBlock(x, below, pitch, columns, rowsBelow, !left, false, space)
                : new EffectBlock(beside, top, pitch, columns, rows, !left, false, space);
    }
}
