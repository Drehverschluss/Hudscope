package com.drehverschluss.hudscope.screen.book;

import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** The search field: dark letters without a shadow on paper. */
final class BookSearch extends EditBox {
    private static final int PAD = 4;
    private static final int SELECTION = 0xFF9DB8E0;
    private static final long BLINK = 300;

    private final Font font;
    private final Component hint;

    BookSearch(Font font, int x, int y, int width, int height, Component name, boolean hinted) {
        super(font, x, y, width, height, name);
        this.font = font;
        this.hint = hinted ? name : CommonComponents.EMPTY;
        setMaxLength(40);
    }

    @Override
    public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(getX(), getY(), getX() + width, getY() + height, BookArt.EDGE);
        g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, BookArt.PALE_PAPER);
        int x = getX() + PAD;
        int y = getY() + (height - 7) / 2;
        int room = width - 2 * PAD;
        if (getValue().isEmpty() && !isFocused()) {
            BookArt.text(g, font, hint, x, y, room, 0xFF9A8260);
            return;
        }
        // the end of the text up to the cursor always fits
        String value = getValue();
        int cursor = getCursorPosition();
        int start = 0;
        while (font.width(value.substring(start, cursor)) > room - 1) {
            start++;
        }
        String visible = font.plainSubstrByWidth(value.substring(start), room);
        int cursorX = x + font.width(value.substring(start, cursor));
        String marked = getHighlighted();
        if (!marked.isEmpty()) {
            boolean before = value.startsWith(marked, cursor - marked.length());
            int from = before ? Math.max(start, cursor - marked.length()) : cursor;
            int to = before ? cursor : Math.min(start + visible.length(), cursor + marked.length());
            g.fill(x + font.width(value.substring(start, from)), y - 1, x + font.width(value.substring(start, Math.max(from, to))), y + 9, SELECTION);
        }
        g.drawString(font, visible, x, y, BookArt.INK, false);
        if (isFocused() && Util.getMillis() / BLINK % 2 == 0) {
            g.fill(cursorX, y - 1, cursorX + 1, y + 8, BookArt.INK);
        }
    }
}
