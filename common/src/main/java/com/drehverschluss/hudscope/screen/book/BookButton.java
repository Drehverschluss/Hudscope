package com.drehverschluss.hudscope.screen.book;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** A button of the skill book: brown leather with light and dark edges. */
final class BookButton extends AbstractButton {
    private static final int EDGE = 0xFF1E0D06;
    private static final int GROUND = 0xFF6F3A20;
    private static final int HOVER = 0xFF8A4C2B;
    private static final int LIGHT = 0xFFA7653A;
    private static final int SHADE = 0xFF43200F;
    private static final int TEXT = 0xFFFFE9C4;
    private static final int CHOSEN = 0xFFF0C987;
    private static final int OFF = 0xFFB48F6C;

    private final Runnable action;
    private final Supplier<Component> label;
    /** In golden letters: what it says is so. */
    private final Supplier<Boolean> chosen;

    BookButton(int x, int y, int width, int height, Supplier<Component> label, Component tooltip, Supplier<Boolean> chosen, Runnable action) {
        super(x, y, width, height, label.get());
        this.label = label;
        this.chosen = chosen;
        this.action = action;
        setTooltip(Tooltip.create(tooltip));
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        setMessage(label.get());
        int right = getX() + width;
        int bottom = getY() + height;
        g.fill(getX(), getY(), right, bottom, active && isHoveredOrFocused() ? BookArt.WHITE : EDGE);
        g.fill(getX() + 1, getY() + 1, right - 1, bottom - 1, SHADE);
        g.fill(getX() + 1, getY() + 1, right - 2, bottom - 2, LIGHT);
        g.fill(getX() + 2, getY() + 2, right - 2, bottom - 2, active && isHoveredOrFocused() ? HOVER : GROUND);
        Font font = Minecraft.getInstance().font;
        int room = width - 6;
        int w = Math.min(room, font.width(getMessage()));
        int color = !active ? OFF : chosen.get() ? CHOSEN : TEXT;
        BookArt.text(g, font, getMessage(), getX() + (width - w) / 2, getY() + (height - 7) / 2, room, color);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
