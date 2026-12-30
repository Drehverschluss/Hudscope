package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.SkillBar;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.PartTint;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.hud.ThemeDraw;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.SkillBars;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.lwjgl.opengl.GL11;

/**
 * Draws the content of the skill row and the skill bars 2 and 3 ({@link #bar}). Order: icons → bright edge of the selected spell and of the
 * one being cast and cooldown veils → frames (their rivets reach into the corners of the inside) → what the theme wants in front of them →
 * cooldown numbers, charges and keys. While the key of a slot goes to the hotbar, the slot is dark and has no key.
 */
public final class SkillRenderer {
    private static final int ICON_SIZE = 16;
    private static final int TICKS_PER_SECOND = 20;

    private SkillRenderer() {}

    /** Where nine slots are: the first one, and the way from one to the next. */
    private record Row(int x, int y, int stepX, int stepY) {
        static Row belt(Layout l) {
            return new Row(l.skillX(0), l.skillY(), Layout.SLOT_PITCH, 0);
        }

        int slotX(int i) {
            return x + i * stepX;
        }

        int slotY(int i) {
            return y + i * stepY;
        }

        int iconX(int i) {
            return slotX(i) + Layout.ICON_X - Layout.SLOT_X;
        }

        int iconY(int i) {
            return slotY(i) + Layout.SLOT_INNER_Y;
        }
    }

    /** The skill row of the belt. @param inFront draws what belongs between the frames and the cooldown numbers (leaves blending on) */
    static void render(GuiGraphics g, Layout l, HudState.Skills skills, float partialTick, Runnable inFront) {
        slots(g, Row.belt(l), skills.slots(), partialTick, inFront);
    }

    /**
     * The skill bar 2 or 3 with all nine slots, across or upright: only the slot frames of the theme on a dark ground, which in the belt is
     * part of its graphic. What the frames have beyond their places lies behind all of them.
     */
    public static void bar(GuiGraphics g, Layout l, HudPart part, HudState.Skills skills, float partialTick) {
        HudLayout.Rect place = l.parts().plain(part);
        boolean upright = HudLayout.placement(part).vertical();
        Row row = new Row(place.x(), place.y(), upright ? 0 : Layout.SLOT_PITCH, upright ? Layout.SKILL_BAR_PITCH : 0);
        List<HudState.Skills.Slot> slots = skills.bar(SkillBars.number(part));
        if (ThemeManager.decorations()) {
            overhangs(g, row, slots);
        }
        int fill = ThemeManager.colors().skillBarFill();
        g.drawManaged(() -> {
            for (int i = 0; i < Layout.SKILLS; i++) {
                ground(g, row.slotX(i), row.slotY(i), fill);
            }
        });
        slots(g, row, slots, partialTick, () -> { });
        RenderSystem.disableBlend();
    }

    /** One pixel smaller than the slot all around, without its corners: the frames of the themes lie on it. */
    private static void ground(GuiGraphics g, int x, int y, int color) {
        int right = x + Layout.SLOT_WIDTH - 1;
        int bottom = y + Layout.SLOT_HEIGHT - 1;
        g.fill(x + 2, y + 1, right - 1, y + 2, color);
        g.fill(x + 1, y + 2, right, bottom - 1, color);
        g.fill(x + 2, bottom - 1, right - 1, bottom, color);
    }

    private static void slots(GuiGraphics g, Row row, List<HudState.Skills.Slot> slots, float partialTick, Runnable inFront) {
        int count = Math.min(slots.size(), Layout.SKILLS);
        functions(g, row, slots, count);
        blend();
        for (int i = 0; i < count; i++) {
            ResourceLocation icon = slots.get(i).icon();
            if (icon != null) {
                float light = slots.get(i).bypassed() ? BeltStyle.BYPASSED : 1f;
                PartTint.setColor(g, light, light, light, 1f);
                g.blit(icon, row.iconX(i), row.iconY(i), 0f, 0f, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            }
        }
        PartTint.setColor(g, 1f, 1f, 1f, 1f);
        if (count > 0) {
            g.drawManaged(() -> {
                SkillBar bar = HudSources.skills();
                for (int i = 0; i < count; i++) {
                    HudState.Skills.Slot slot = slots.get(i);
                    if (slot.free()) {
                        continue;
                    }
                    int x = row.slotX(i) + Layout.SLOT_INNER_X;
                    int y = row.slotY(i) + Layout.SLOT_INNER_Y;
                    if (slot.casting()) {
                        g.renderOutline(x, y, Layout.SLOT_INNER_WIDTH, Layout.SLOT_INNER_HEIGHT, frameColor(slot));
                    } else if (slot.selected()) {
                        g.renderOutline(x, y, Layout.SLOT_INNER_WIDTH, Layout.SLOT_INNER_HEIGHT, BeltStyle.SELECTED);
                    }
                    veil(g, x, y, bar.cooldown(slot, partialTick));
                }
            });
            blend();
        }
        frames(g, row, slots);
        inFront.run();
        if (count > 0) {
            g.drawManaged(() -> {
                for (int i = 0; i < count; i++) {
                    texts(g, row.iconX(i), row.iconY(i), slots.get(i));
                }
            });
        }
    }

    /** The functions of the controls screen: their item, or their letters on a plain key cap. */
    private static void functions(GuiGraphics g, Row row, List<HudState.Skills.Slot> slots, int count) {
        boolean items = false;
        boolean signs = false;
        for (int i = 0; i < count; i++) {
            HudState.Skills.Slot slot = slots.get(i);
            if (!slot.item().isEmpty()) {
                g.renderFakeItem(slot.item(), row.iconX(i), row.iconY(i));
                items = true;
            }
            signs |= !slot.sign().isEmpty();
        }
        if (items) {
            // items stand in front of everything drawn after them, also of the frames and keys
            g.flush();
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
        if (signs) {
            g.drawManaged(() -> {
                for (int i = 0; i < count; i++) {
                    if (!slots.get(i).sign().isEmpty()) {
                        keyCap(g, row.iconX(i), row.iconY(i), slots.get(i).sign());
                    }
                }
            });
        }
    }

    /** A plain key cap, 16 x 11, with up to three letters; inside of {@code drawManaged}. */
    public static void keyCap(GuiGraphics g, int x, int y, String sign) {
        g.fill(x + 1, y, x + 15, y + 11, BeltStyle.KEY_CAP_EDGE);
        g.fill(x + 2, y + 1, x + 14, y + 8, BeltStyle.KEY_CAP);
        g.fill(x + 2, y + 8, x + 14, y + 10, BeltStyle.KEY_CAP_SIDE);
        PixelFont.draw(g, sign, x + (ICON_SIZE - PixelFont.width(sign)) / 2, y + 2, BeltStyle.KEY_CAP_TEXT);
    }

    /** Covers the remaining share of the inside from the bottom, like the cooldown of vanilla items. */
    private static void veil(GuiGraphics g, int x, int y, float cooldown) {
        int height = Layout.SLOT_INNER_HEIGHT;
        int rows = Mth.clamp(Mth.ceil(height * cooldown), 0, height);
        if (rows > 0) {
            g.fill(x, y + height - rows, x + Layout.SLOT_INNER_WIDTH, y + height, ThemeManager.colors().cooldownVeil());
        }
    }

    /** There is a spell in this slot. */
    private static boolean filled(List<HudState.Skills.Slot> slots, int i) {
        return i < slots.size() && !slots.get(i).free();
    }

    /** Colour of the origin, lighter while the spell is being cast, dark while the keys go to the hotbar. */
    private static int frameColor(HudState.Skills.Slot slot) {
        int color = BeltStyle.skillFrame(slot.origin());
        if (slot.bypassed()) {
            return BeltStyle.mix(0, color, BeltStyle.BYPASSED);
        }
        return slot.casting() ? BeltStyle.mix(color, 0xFFFFFF, BeltStyle.CASTING_LIGHT) : color;
    }

    /** Filled slots get the frame in the colour of the origin, free ones the dashed frame. */
    private static void frames(GuiGraphics g, Row row, List<HudState.Skills.Slot> slots) {
        for (int i = 0; i < Layout.SKILLS; i++) {
            if (filled(slots, i)) {
                int color = frameColor(slots.get(i));
                PartTint.setColor(g, (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
                ThemeDraw.blit(g, ThemeManager.part(ThemePart.SKILL_FRAME), row.slotX(i), row.slotY(i));
                PartTint.setColor(g, 1f, 1f, 1f, 1f);
            } else {
                ThemeDraw.blit(g, ThemeManager.part(ThemePart.SKILL_FRAME_EMPTY), row.slotX(i), row.slotY(i));
            }
        }
    }

    /** What the frames have beyond their places, tinted like the frames; drawn before every icon ({@code BeltRenderer.belt}). */
    static void overhangs(GuiGraphics g, Layout l, HudState.Skills skills) {
        overhangs(g, Row.belt(l), skills.slots());
    }

    private static void overhangs(GuiGraphics g, Row row, List<HudState.Skills.Slot> slots) {
        Graphic frame = ThemeManager.part(ThemePart.SKILL_FRAME);
        Graphic empty = ThemeManager.part(ThemePart.SKILL_FRAME_EMPTY);
        if ((frame == null || !frame.oversized()) && (empty == null || !empty.oversized())) {
            return;
        }
        blend();
        for (int i = 0; i < Layout.SKILLS; i++) {
            if (filled(slots, i)) {
                int color = frameColor(slots.get(i));
                PartTint.setColor(g, (color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
                ThemeDraw.overhang(g, frame, row.slotX(i), row.slotY(i), ThemeDraw.Clip.NONE);
                PartTint.setColor(g, 1f, 1f, 1f, 1f);
            } else {
                ThemeDraw.overhang(g, empty, row.slotX(i), row.slotY(i), ThemeDraw.Clip.NONE);
            }
        }
    }

    /** Cooldown in the middle, charges in the upper left and key in the lower right corner; all stay inside the icon with their outline. */
    private static void texts(GuiGraphics g, int x, int y, HudState.Skills.Slot slot) {
        if (slot.cooldownTicks() > 0 && HudscopeConfig.showCooldownNumbers()) {
            String text = cooldownText(slot.cooldownTicks());
            PixelFont.draw(g, text, x + (ICON_SIZE - PixelFont.width(text)) / 2, y + Layout.COOLDOWN_TEXT_Y, BeltStyle.COOLDOWN_TEXT);
        }
        if (slot.charges() > 0) {
            PixelFont.draw(g, String.valueOf(slot.charges()), x + 1, y + 1, BeltStyle.CHARGES_TEXT);
        }
        if (!slot.key().isEmpty() && !slot.bypassed() && HudscopeConfig.showKeys()) {
            PixelFont.draw(g, slot.key(), x + ICON_SIZE - 1 - PixelFont.width(slot.key()), y + ICON_SIZE - 1 - PixelFont.HEIGHT, ThemeManager.colors().keyText());
        }
    }

    /** Whole seconds rounded up, from 60 seconds on whole minutes rounded up ("1M" = 60 seconds, "2M" = 61 to 120). */
    static String cooldownText(int ticks) {
        int seconds = Mth.positiveCeilDiv(ticks, TICKS_PER_SECOND);
        return seconds < 60 ? String.valueOf(seconds) : Math.min(99, Mth.positiveCeilDiv(seconds, 60)) + "M";
    }

    /** Also needed after every {@code drawManaged}, which leaves blending off. */
    private static void blend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
