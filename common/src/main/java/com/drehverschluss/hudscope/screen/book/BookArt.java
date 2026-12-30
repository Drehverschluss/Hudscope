package com.drehverschluss.hudscope.screen.book;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.hud.belt.BeltStyle;
import com.drehverschluss.hudscope.hud.belt.SkillRenderer;
import com.drehverschluss.hudscope.state.HudState.Skills.Origin;
import com.drehverschluss.hudscope.state.HudState.Skills.Slot;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.opengl.GL11;

/** The graphics of the skill book, one texture pixel per book pixel, and its colours. */
final class BookArt {
    static final int INK = 0xFF2C1C12;
    static final int BROWN = 0xFF5D4630;
    static final int RED = 0xFF6B1D14;
    static final int ACTIVE = 0xFF8A1C1C;
    static final int MESSAGE = 0xFFC9AB74;
    static final int WARNING = 0xFF8A1C1C;
    static final int PALE_PAPER = 0xFFF2E2BF;
    static final int EDGE = 0xFF3A2010;
    static final int WHITE = 0xFFFFFFFF;
    static final int GOLD = 0xFFFFD84A;
    static final int KEY = 0xFFFFFFFF;
    /** A key that also does something else. */
    static final int KEY_TWICE = 0xFFFF8F82;
    /** A key that only works once its bar is in the belt. */
    static final int KEY_PALE = 0xFF85798F;
    private static final int TWICE = 0xFFE0483C;
    private static final int KNOB = 0xFFD49A5C;
    private static final int KNOB_EDGE = 0xFF17121B;
    /** Over what is pale: the colour of the paper. */
    private static final int VEIL = 0x90E8D5A8;
    private static final int STRIKE = 0xFFA02020;

    private static final int TAB_WIDTH = 140;
    private static final int RULE_WIDTH = 254;
    private static final int RULE_HEIGHT = 7;
    private static final int ICON = 16;

    private static final ResourceLocation RULE = texture("rule");
    private static final ResourceLocation TABS = texture("tabs");
    private static final ResourceLocation FRAME = texture("frame");

    private BookArt() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/skill_book/" + name + ".png");
    }

    private static void image(GuiGraphics g, ResourceLocation texture, int x, int y, int width, int height) {
        blend();
        g.blit(texture, x, y, 0f, 0f, width, height, width, height);
    }

    /** Also needed after {@code drawManaged}, which leaves blending off. */
    static void blend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    static void cover(GuiGraphics g, BookLayout l) {
        image(g, texture(l.large() ? "cover_large" : "cover_small"), l.x(), l.y(), l.width(), l.height());
    }

    static void pages(GuiGraphics g, BookLayout l) {
        image(g, texture(l.large() ? "pages_large" : "pages_small"), l.x(), l.y(), l.width(), l.height());
    }

    /** The dotted line with the diamond, which stays in the middle. */
    static void rule(GuiGraphics g, int x, int y, int width) {
        blend();
        int w = Math.min(width, RULE_WIDTH) / 2 * 2;
        g.blit(RULE, x + (width - w) / 2, y, (RULE_WIDTH - w) / 2f, 0f, w, RULE_HEIGHT, RULE_WIDTH, RULE_HEIGHT);
    }

    /** @param closed with an edge on the right, where it does not go under the page */
    static void tab(GuiGraphics g, int x, int y, int width, boolean selected, boolean closed) {
        blend();
        int w = Math.min(width, TAB_WIDTH);
        g.blit(TABS, x, y, 0f, selected ? 0f : BookLayout.TAB_HEIGHT, w, BookLayout.TAB_HEIGHT, TAB_WIDTH, 2 * BookLayout.TAB_HEIGHT);
        if (closed) {
            g.fill(x + w - 1, y, x + w, y + BookLayout.TAB_HEIGHT, 0xFF2A0608);
        }
    }

    // ------------------------------------------------------------------------------------------------ slots

    static void emptySlot(GuiGraphics g, BookLayout l, int x, int y) {
        image(g, texture(l.large() ? "slot_large" : "slot_small"), x, y, l.slot(), l.slot());
    }

    /** A slot with a spell or function. @param hidden crossed out */
    static void slot(GuiGraphics g, BookLayout l, int x, int y, Slot slot, boolean pale, boolean hidden) {
        emptySlot(g, l, x, y);
        int iconX = x + l.icon();
        int iconY = y + l.icon();
        icon(g, iconX, iconY, slot);
        frame(g, l, x, y, frameColor(slot));
        if (pale || hidden) {
            veil(g, l, x, y);
        }
        if (hidden) {
            for (int i = 0; i < ICON; i++) {
                g.fill(iconX + i, iconY + ICON - 1 - i, iconX + Math.min(i + 2, ICON), iconY + ICON - i, STRIKE);
            }
        }
    }

    /** The short name of a key in the lower right corner of a slot. */
    static void key(GuiGraphics g, BookLayout l, int x, int y, String key, int color) {
        if (!key.isEmpty()) {
            int right = x + l.icon() + ICON - 1;
            int bottom = y + l.icon() + ICON - 1;
            g.drawManaged(() -> PixelFont.draw(g, key, right - PixelFont.width(key), bottom - PixelFont.HEIGHT, color));
            blend();
        }
    }

    /** How a continuous spell is cast: H while the key is held, 1X from one press to the next. */
    static void knob(GuiGraphics g, BookLayout l, int slotX, int slotY, boolean once, boolean hovered) {
        int x = l.knobX(slotX);
        int y = l.knobY(slotY);
        g.fill(x, y, x + BookLayout.KNOB_WIDTH, y + BookLayout.KNOB_HEIGHT, hovered ? WHITE : KNOB_EDGE);
        g.fill(x + 1, y + 1, x + BookLayout.KNOB_WIDTH - 1, y + BookLayout.KNOB_HEIGHT - 1, KNOB);
        String sign = once ? "1X" : "H";
        g.drawManaged(() -> PixelFont.draw(g, sign, x + (BookLayout.KNOB_WIDTH - PixelFont.width(sign)) / 2, y + 2, KNOB_EDGE, KNOB));
        blend();
    }

    /** Around a slot whose key also does something else. */
    static void twice(GuiGraphics g, BookLayout l, int x, int y) {
        outline(g, l, x, y, TWICE);
        g.renderOutline(x, y, l.slot(), l.slot(), TWICE);
    }

    static void veil(GuiGraphics g, BookLayout l, int x, int y) {
        pale(g, x, y, l.slot(), l.slot());
    }

    static void pale(GuiGraphics g, int x, int y, int width, int height) {
        g.fill(x, y, x + width, y + height, VEIL);
    }

    private static void frame(GuiGraphics g, BookLayout l, int x, int y, int color) {
        if (l.large()) {
            g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
            image(g, FRAME, x, y, l.slot(), l.slot());
            g.setColor(1f, 1f, 1f, 1f);
        } else {
            g.renderOutline(x, y, l.slot(), l.slot(), color);
        }
    }

    static void icon(GuiGraphics g, int x, int y, Slot slot) {
        g.fill(x - 1, y - 1, x + ICON + 1, y + ICON + 1, 0xFF17121B);
        if (slot.icon() != null) {
            image(g, slot.icon(), x, y, ICON, ICON);
        } else if (!slot.item().isEmpty()) {
            item(g, slot.item(), x, y);
        } else if (!slot.sign().isEmpty()) {
            g.drawManaged(() -> SkillRenderer.keyCap(g, x, y + 2, slot.sign()));
        }
    }

    static void picture(GuiGraphics g, ResourceLocation texture, int x, int y) {
        image(g, texture, x, y, ICON, ICON);
    }

    /** The sign of the functions of the controls screen: a key. */
    static void keySign(GuiGraphics g, int x, int y) {
        g.drawManaged(() -> SkillRenderer.keyCap(g, x, y + 2, "A"));
        blend();
    }

    static void item(GuiGraphics g, ItemStack stack, int x, int y) {
        g.renderFakeItem(stack, x, y);
        afterItems(g);
    }

    /** Items stand in front of everything drawn after them, so the depth is cleared. */
    static void afterItems(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    /** Around a slot: light inside, dark outside. */
    static void ring(GuiGraphics g, BookLayout l, int x, int y, int color) {
        int size = l.slot();
        g.renderOutline(x - 1, y - 1, size + 2, size + 2, color);
        g.renderOutline(x - 2, y - 2, size + 4, size + 4, INK);
    }

    static void outline(GuiGraphics g, BookLayout l, int x, int y, int color) {
        g.renderOutline(x - 1, y - 1, l.slot() + 2, l.slot() + 2, color);
    }

    private static int frameColor(Slot slot) {
        return slot.icon() == null ? 0xFF48CCBA : BeltStyle.skillFrame(slot.origin());
    }

    /** The colour of an origin as text on the paper. */
    static int ink(Origin origin) {
        return switch (origin) {
            case CLASS -> 0xFF66269C;
            case WEAPON -> 0xFF1D4A94;
            case RELIC -> 0xFF6F4700;
            case ARMOR -> 0xFF434851;
            case UNKNOWN -> BROWN;
        };
    }

    static final int CONTROLS_INK = 0xFF0F5A50;

    // ------------------------------------------------------------------------------------------------ text

    /** One line on the paper, cut with three dots where it is too long. @return whether it was cut */
    static boolean text(GuiGraphics g, Font font, FormattedText text, int x, int y, int width, int color) {
        FormattedCharSequence line = cut(font, text, width);
        g.drawString(font, line, x, y, color, false);
        return font.width(text) > width;
    }

    static FormattedCharSequence cut(Font font, FormattedText text, int width) {
        if (font.width(text) <= width) {
            return Language.getInstance().getVisualOrder(text);
        }
        FormattedText start = font.substrByWidth(text, Math.max(0, width - font.width(CommonComponents.ELLIPSIS)));
        return Language.getInstance().getVisualOrder(FormattedText.composite(start, CommonComponents.ELLIPSIS));
    }

    /** The text of a mod without its colours, which are made for a dark tooltip, and without spaces at the beginning. */
    static MutableComponent plain(Component text) {
        MutableComponent out = Component.empty();
        text.visit((style, part) -> {
            String s = out.getSiblings().isEmpty() ? part.stripLeading() : part;
            if (!s.isEmpty()) {
                out.append(Component.literal(s).withStyle(style.withColor((TextColor) null).withBold(false)));
            }
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    /** At most so many lines; the last one is cut if there are more. */
    static List<FormattedCharSequence> lines(Font font, Component text, int width, int max) {
        List<FormattedText> lines = font.getSplitter().splitLines(text, width, Style.EMPTY);
        if (lines.size() <= max) {
            return lines.stream().map(Language.getInstance()::getVisualOrder).toList();
        }
        List<FormattedCharSequence> out = new ArrayList<>(lines.subList(0, max - 1).stream().map(Language.getInstance()::getVisualOrder).toList());
        // the space where a line was broken belongs to none of the two
        StringBuilder rest = new StringBuilder();
        for (FormattedText line : lines.subList(max - 1, lines.size())) {
            rest.append(rest.isEmpty() ? "" : " ").append(line.getString());
        }
        out.add(cut(font, FormattedText.of(rest.toString()), width));
        return out;
    }
}
