package com.drehverschluss.hudscope.screen.book;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

/**
 * Where everything in the skill book is, in book pixels: one GUI pixel, or less where the screen has no room for the book ({@link #scale}).
 * There are two sizes of the book. The large one is taken if it fits, else the small one. Only if not even that fits, the book is drawn a GUI
 * step smaller, so its pixels stay sharp. What does not fit on a page scrolls.
 *
 * @param large the large book
 * @param scale GUI pixels per book pixel, at most 1
 * @param x     left edge of the book
 * @param y     upper edge of the book
 */
record BookLayout(boolean large, double scale, int x, int y) {
    private static final int LARGE_WIDTH = 592;
    private static final int LARGE_HEIGHT = 306;
    private static final int SMALL_WIDTH = 400;
    private static final int SMALL_HEIGHT = 232;
    /** Room for the notch of a bookmark at the edge of the screen. */
    private static final int MARGIN = 2;
    static final int SLOTS = 9;

    static BookLayout of(int guiWidth, int guiHeight, double guiScale) {
        for (int step = (int) guiScale; step >= 1; step--) {
            double scale = step / guiScale;
            BookLayout large = at(true, scale, guiWidth, guiHeight);
            if (large.fits(guiWidth, guiHeight)) {
                return large;
            }
            BookLayout small = at(false, scale, guiWidth, guiHeight);
            if (small.fits(guiWidth, guiHeight)) {
                return small;
            }
        }
        double scale = Math.min(guiWidth / (double) (SMALL_WIDTH + tabOut(false, true) + 2 * MARGIN), guiHeight / (double) (SMALL_HEIGHT + 2 * MARGIN));
        return at(false, Math.min(1 / guiScale, scale), guiWidth, guiHeight);
    }

    private static BookLayout at(boolean large, double scale, int guiWidth, int guiHeight) {
        int width = Mth.floor(guiWidth / scale);
        int height = Mth.floor(guiHeight / scale);
        int w = large ? LARGE_WIDTH : SMALL_WIDTH;
        int h = large ? LARGE_HEIGHT : SMALL_HEIGHT;
        return new BookLayout(large, scale, Math.max((width - w) / 2, tabOut(large, true) + MARGIN), (height - h) / 2);
    }

    private boolean fits(int guiWidth, int guiHeight) {
        return x + width() <= Mth.floor(guiWidth / scale) && y >= 0 && y + height() <= Mth.floor(guiHeight / scale);
    }

    private int pick(int inLarge, int inSmall) {
        return large ? inLarge : inSmall;
    }

    int width() {
        return pick(LARGE_WIDTH, SMALL_WIDTH);
    }

    int height() {
        return pick(LARGE_HEIGHT, SMALL_HEIGHT);
    }

    /** GUI pixels to book pixels. */
    double toBook(double gui) {
        return gui / scale;
    }

    /** Only draws inside of this area (book pixels) until {@code disableScissor}. */
    void scissor(GuiGraphics g, int left, int top, int right, int bottom) {
        g.enableScissor(Mth.floor(left * scale), Mth.floor(top * scale), Mth.ceil(right * scale), Mth.ceil(bottom * scale));
    }

    // ------------------------------------------------------------------------------------------------ bookmarks

    static final int TAB_HEIGHT = 27;

    /** How far a closed bookmark stands out of the book. */
    static int tabOut(boolean large, boolean selected) {
        return large ? selected ? 37 : 29 : selected ? 24 : 20;
    }

    int tabOut(boolean selected) {
        return tabOut(large, selected);
    }

    /** They move together if there are many. */
    int tabY(int i, int count) {
        int room = pick(222, 170);
        int pitch = count <= 1 ? 0 : Math.min(pick(34, 31), (room - TAB_HEIGHT) / (count - 1));
        return y + pick(48, 36) + i * pitch;
    }

    // ------------------------------------------------------------------------------------------------ slots

    int slot() {
        return pick(24, 18);
    }

    /** From one spell of the list to the next. */
    int pitch() {
        return pick(26, 18);
    }

    /** From the edge of a slot to its icon. */
    int icon() {
        return (slot() - 16) / 2;
    }

    // ------------------------------------------------------------------------------------------------ left page

    int left() {
        return x + pick(23, 16);
    }

    int leftWidth() {
        return pick(250, 162);
    }

    int titleY() {
        return y + pick(18, 14);
    }

    int titleScale() {
        return pick(2, 1);
    }

    int subtitleY() {
        return y + pick(35, 24);
    }

    int searchWidth() {
        return pick(95, 74);
    }

    int searchY() {
        return y + pick(21, 14);
    }

    int searchHeight() {
        return pick(18, 14);
    }

    int upperRuleY() {
        return y + pick(45, 33);
    }

    int listY() {
        return y + pick(54, 41);
    }

    /** Four rows of slots. */
    int listHeight() {
        return 4 * pitch() - pitch() + slot();
    }

    /** Room for the names of the origins beside the slots. */
    int groupWidth() {
        return pick(69, 66);
    }

    int lowerRuleY() {
        return y + pick(163, 115);
    }

    int detailY() {
        return y + pick(173, 123);
    }

    int placeY() {
        return y + pick(201, 143);
    }

    int valuesY() {
        return y + pick(213, 153);
    }

    /** @param button there is a button below them */
    int valuesHeight(boolean button) {
        return button ? pick(36, 29) : pick(54, 39);
    }

    /** Below the values: how a continuous spell is cast, or the item of a function. */
    int choiceY() {
        return y + pick(251, 184);
    }

    int choiceHeight() {
        return pick(16, 12);
    }

    /** The functions of the controls screen in the list. */
    int functionColumns() {
        return pick(2, 1);
    }

    int functionHeight() {
        return pick(20, 18);
    }

    int categoryHeight() {
        return pick(13, 12);
    }

    int line() {
        return pick(11, 10);
    }

    int unplacedY() {
        return y + pick(272, 198);
    }

    // ------------------------------------------------------------------------------------------------ right page

    int right() {
        return x + pick(320, 223);
    }

    int rightWidth() {
        return pick(250, 162);
    }

    int barY(int bar) {
        return y + pick(17, 13) + bar * pick(45, 33);
    }

    int barButtonWidth() {
        return pick(66, 64);
    }

    int barButtonHeight() {
        return pick(14, 11);
    }

    int slotsY(int bar) {
        return barY(bar) + pick(17, 13);
    }

    int slotX(int slot) {
        return right() + slot * pick(28, 18);
    }

    int rightRuleY() {
        return y + pick(152, 111);
    }

    /** Whether the bars share their keys. */
    int keyModeY() {
        return y + pick(161, 119);
    }

    /** The key for the next bar. */
    int nextBarY() {
        return y + pick(180, 133);
    }

    int keyRowHeight() {
        return pick(16, 12);
    }

    int nextBarKeyWidth() {
        return pick(34, 44);
    }

    int nextBarButtonWidth() {
        return pick(60, 70);
    }

    int nextBarKeyX() {
        return right() + rightWidth() - nextBarButtonWidth() - 4 - nextBarKeyWidth();
    }

    /** The sign on a slot for how a continuous spell is cast: over its upper left corner. */
    int knobX(int slotX) {
        return slotX - pick(3, 0);
    }

    int knobY(int slotY) {
        return slotY - pick(4, 0);
    }

    static final int KNOB_WIDTH = 11;
    static final int KNOB_HEIGHT = 9;

    int messageY() {
        return y + pick(200, 147);
    }

    int messageLines() {
        return pick(3, 2);
    }

    int messageHeight() {
        return messageLines() * 10 + 5;
    }

    int buttonHeight() {
        return pick(17, 13);
    }

    int buttonY(int row) {
        return y + pick(243, 174) + row * (buttonHeight() + pick(4, 2));
    }

    int buttonWidth() {
        return (rightWidth() - 4) / 2;
    }

    int buttonX(int column) {
        return right() + column * (buttonWidth() + 4);
    }
}
