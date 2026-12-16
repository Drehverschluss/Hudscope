package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.theme.ThemeManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Own 3 x 5 pixel font for the small texts of the HUD (keys, cooldowns, later effect times): digits, A-Z, a few signs,
 * arrows and the mouse symbols (pressed button in an accent colour). M, N and W are wider, at 3 px they look like H. Always drawn 1:1 in HUD pixels with a dark outline on all eight sides, so it stays on the
 * pixel grid at every GUI scale. The glyphs are a table in the code, not a texture: a text becomes a few coloured
 * rectangles, so all small texts of the HUD go out in one draw call (callers draw inside {@code drawManaged}).
 */
public final class PixelFont {
    /** Height of letters and digits; the mouse symbols rise 2 px above it. */
    public static final int HEIGHT = 5;
    public static final char MOUSE_LEFT = '';
    public static final char MOUSE_RIGHT = '';
    public static final char MOUSE_MIDDLE = '';

    private static final int MAX_HEIGHT = 7;
    /** Pressed button of the mouse symbols. */
    private static final int ACCENT = 0xFF6420;
    private static final char UNKNOWN = '?';
    // kinds of pixels
    private static final int NONE = 0;
    private static final int EDGE = 1;
    private static final int FILL = 2;
    private static final int MARK = 3;

    private static final Map<Character, String[]> GLYPHS = new HashMap<>();
    private static final Map<String, Shape> CACHE = new HashMap<>();

    static {
        glyph('0', "###", "#.#", "#.#", "#.#", "###");
        glyph('1', ".#.", "##.", ".#.", ".#.", "###");
        glyph('2', "###", "..#", "###", "#..", "###");
        glyph('3', "###", "..#", ".##", "..#", "###");
        glyph('4', "#.#", "#.#", "###", "..#", "..#");
        glyph('5', "###", "#..", "###", "..#", "###");
        glyph('6', "###", "#..", "###", "#.#", "###");
        glyph('7', "###", "..#", "..#", ".#.", ".#.");
        glyph('8', "###", "#.#", "###", "#.#", "###");
        glyph('9', "###", "#.#", "###", "..#", "###");
        glyph('A', ".#.", "#.#", "###", "#.#", "#.#");
        glyph('B', "##.", "#.#", "##.", "#.#", "##.");
        glyph('C', ".##", "#..", "#..", "#..", ".##");
        glyph('D', "##.", "#.#", "#.#", "#.#", "##.");
        glyph('E', "###", "#..", "##.", "#..", "###");
        glyph('F', "###", "#..", "##.", "#..", "#..");
        glyph('G', ".##", "#..", "#.#", "#.#", ".##");
        glyph('H', "#.#", "#.#", "###", "#.#", "#.#");
        glyph('I', "###", ".#.", ".#.", ".#.", "###");
        glyph('J', "..#", "..#", "..#", "#.#", ".#.");
        glyph('K', "#.#", "#.#", "##.", "#.#", "#.#");
        glyph('L', "#..", "#..", "#..", "#..", "###");
        glyph('M', "#...#", "##.##", "#.#.#", "#...#", "#...#");
        glyph('N', "#..#", "##.#", "#.##", "#..#", "#..#");
        glyph('O', ".#.", "#.#", "#.#", "#.#", ".#.");
        glyph('P', "##.", "#.#", "##.", "#..", "#..");
        glyph('Q', ".#.", "#.#", "#.#", "##.", ".##");
        glyph('R', "##.", "#.#", "##.", "#.#", "#.#");
        glyph('S', ".##", "#..", ".#.", "..#", "##.");
        glyph('T', "###", ".#.", ".#.", ".#.", ".#.");
        glyph('U', "#.#", "#.#", "#.#", "#.#", "###");
        glyph('V', "#.#", "#.#", "#.#", "#.#", ".#.");
        glyph('W', "#...#", "#...#", "#.#.#", "##.##", "#...#");
        glyph('X', "#.#", "#.#", ".#.", "#.#", "#.#");
        glyph('Y', "#.#", "#.#", ".#.", ".#.", ".#.");
        glyph('Z', "###", "..#", ".#.", "#..", "###");
        // German umlauts, single keys on German keyboards
        glyph('Ä', "#.#", ".#.", "#.#", "###", "#.#");
        glyph('Ö', "#.#", "...", "###", "#.#", "###");
        glyph('Ü', "#.#", "...", "#.#", "#.#", "###");
        glyph(' ', "..", "..", "..", "..", "..");
        glyph('.', ".", ".", ".", ".", "#");
        glyph(',', "..", "..", "..", ".#", "#.");
        glyph(':', ".", "#", ".", "#", ".");
        glyph(';', "..", ".#", "..", ".#", "#.");
        glyph('-', "...", "...", "###", "...", "...");
        glyph('+', "...", ".#.", "###", ".#.", "...");
        glyph('=', "...", "###", "...", "###", "...");
        glyph('/', "..#", "..#", ".#.", "#..", "#..");
        glyph('\\', "#..", "#..", ".#.", "..#", "..#");
        glyph('\'', "#", "#", ".", ".", ".");
        glyph('`', "#.", ".#", "..", "..", "..");
        glyph('´', ".#", "#.", "..", "..", "..");
        glyph('^', ".#.", "#.#", "...", "...", "...");
        glyph('#', "#.#", "###", "#.#", "###", "#.#");
        glyph('°', "##", "##", "..", "..", "..");
        glyph('<', "..#", ".#.", "#..", ".#.", "..#");
        glyph('[', "##", "#.", "#.", "#.", "##");
        glyph(']', "##", ".#", ".#", ".#", "##");
        glyph('?', "##.", "..#", ".#.", "...", ".#.");
        // arrows: up, down, left, right
        glyph('↑', ".#.", "###", ".#.", ".#.", ".#.");
        glyph('↓', ".#.", ".#.", ".#.", "###", ".#.");
        glyph('←', "..#..", ".#...", "#####", ".#...", "..#..");
        glyph('→', "..#..", "...#.", "#####", "...#.", "..#..");
        glyph(MOUSE_LEFT, ".o.#.", "oo.##", "oo.##", ".....", "#####", "#####", ".###.");
        glyph(MOUSE_RIGHT, ".#.o.", "##.oo", "##.oo", ".....", "#####", "#####", ".###.");
        glyph(MOUSE_MIDDLE, ".#o#.", "##o##", "##o##", ".....", "#####", "#####", ".###.");
    }

    private PixelFont() {}

    /** Rows from top to bottom: # = text colour, o = accent colour. */
    private static void glyph(char c, String... rows) {
        GLYPHS.put(c, rows);
    }

    /** The font has a glyph for this character (capital letters only). */
    public static boolean has(char c) {
        return GLYPHS.containsKey(c);
    }

    /** Width without the outline. */
    public static int width(String text) {
        return shape(text).width;
    }

    /**
     * Draws the text with its top left pixel at {@code (x, y)}; the outline is one pixel around it. Lower case is not
     * supported, unknown characters become a question mark. Call inside {@code GuiGraphics.drawManaged}.
     *
     * @param color ARGB, the alpha also applies to the outline and the accent colour
     */
    public static void draw(GuiGraphics g, String text, int x, int y, int color) {
        draw(g, text, x, y, color, ThemeManager.colors().textOutline());
    }

    /** @param outline its alpha is ignored */
    public static void draw(GuiGraphics g, String text, int x, int y, int color, int outline) {
        int alpha = color & 0xFF000000;
        for (Run r : shape(text).runs) {
            int c = r.kind == FILL ? color : alpha | (r.kind == MARK ? ACCENT : outline & 0xFFFFFF);
            g.fill(x + r.x, y + r.y, x + r.x + r.length, y + r.y + 1, c);
        }
    }

    /** One row piece of a text, relative to its top left pixel. */
    private record Run(int x, int y, int length, int kind) {}

    private record Shape(int width, List<Run> runs) {}

    private static Shape shape(String text) {
        Shape shape = CACHE.get(text);
        if (shape == null) {
            if (CACHE.size() >= 2048) {
                CACHE.clear();
            }
            shape = build(text);
            CACHE.put(text, shape);
        }
        return shape;
    }

    private static Shape build(String text) {
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            width += rows(text.charAt(i))[0].length() + (i > 0 ? 1 : 0);
        }
        // all glyphs stand on the same line; one free pixel around them for the outline
        char[][] set = new char[MAX_HEIGHT + 2][width + 2];
        int left = 1;
        for (int i = 0; i < text.length(); i++) {
            String[] rows = rows(text.charAt(i));
            int top = 1 + MAX_HEIGHT - rows.length;
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    set[top + y][left + x] = rows[y].charAt(x);
                }
            }
            left += rows[0].length() + 1;
        }
        List<Run> runs = new ArrayList<>();
        for (int y = 0; y < set.length; y++) {
            int x = 0;
            while (x < width + 2) {
                int kind = kind(set, x, y);
                int start = x;
                while (x < width + 2 && kind(set, x, y) == kind) {
                    x++;
                }
                if (kind != NONE) {
                    runs.add(new Run(start - 1, y - 1 - (MAX_HEIGHT - HEIGHT), x - start, kind));
                }
            }
        }
        return new Shape(width, List.copyOf(runs));
    }

    private static String[] rows(char c) {
        String[] rows = GLYPHS.get(c);
        return rows != null ? rows : GLYPHS.get(UNKNOWN);
    }

    private static boolean filled(char c) {
        return c == '#' || c == 'o';
    }

    private static boolean filled(char[] row, int from, int to) {
        for (int x = from; x < to; x++) {
            if (filled(row[x])) {
                return true;
            }
        }
        return false;
    }

    /** A pixel next to a filled one belongs to the outline, also a gap between two filled ones (no background shines through). */
    private static int kind(char[][] set, int x, int y) {
        if (filled(set[y][x])) {
            return set[y][x] == 'o' ? MARK : FILL;
        }
        if (filled(set[y], 0, x) && filled(set[y], x + 1, set[y].length)) {
            return EDGE;
        }
        for (int ny = Math.max(0, y - 1); ny <= Math.min(set.length - 1, y + 1); ny++) {
            for (int nx = Math.max(0, x - 1); nx <= Math.min(set[ny].length - 1, x + 1); nx++) {
                if (filled(set[ny][nx])) {
                    return EDGE;
                }
            }
        }
        return NONE;
    }
}
