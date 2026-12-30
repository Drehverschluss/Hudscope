package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.SkillBar;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.hud.ThemeDraw;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Draws the content of the skill row. Order: icons → bright edge of the selected spell and of the one being cast and cooldown veils → frames
 * (their rivets reach into the corners of the inside) → what the theme wants in front of them → cooldown numbers, charges and keys. While the
 * key of a slot goes to the hotbar, the slot is dark and has no key.
 */
public final class SkillRenderer {
    private static final int ICON_SIZE = 16;
    private static final int TICKS_PER_SECOND = 20;

    private SkillRenderer() {}

    /** @param inFront draws what belongs between the frames and the cooldown numbers (leaves blending on) */
    static void render(GuiGraphics g, Layout l, HudState.Skills skills, float partialTick, Runnable inFront) {
        List<HudState.Skills.Slot> slots = skills.slots();
        int count = Math.min(slots.size(), Layout.SKILLS);
        blend();
        for (int i = 0; i < count; i++) {
            ResourceLocation icon = slots.get(i).icon();
            if (icon != null) {
                float light = slots.get(i).bypassed() ? BeltStyle.BYPASSED : 1f;
                g.setColor(light, light, light, 1f);
                g.blit(icon, l.skillIconX(i), l.skillIconY(), 0f, 0f, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            }
        }
        g.setColor(1f, 1f, 1f, 1f);
        if (count > 0) {
            g.drawManaged(() -> {
                SkillBar bar = HudSources.skills();
                for (int i = 0; i < count; i++) {
                    HudState.Skills.Slot slot = slots.get(i);
                    if (slot.free()) {
                        continue;
                    }
                    int x = l.skillX(i) + Layout.SLOT_INNER_X;
                    int y = l.skillY() + Layout.SLOT_INNER_Y;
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
        frames(g, l, skills);
        inFront.run();
        if (count > 0) {
            g.drawManaged(() -> {
                for (int i = 0; i < count; i++) {
                    texts(g, l, i, slots.get(i));
                }
            });
        }
    }

    /** Covers the remaining share of the inside from the bottom, like the cooldown of vanilla items. */
    private static void veil(GuiGraphics g, int x, int y, float cooldown) {
        int height = Layout.SLOT_INNER_HEIGHT;
        int rows = Mth.clamp(Mth.ceil(height * cooldown), 0, height);
        if (rows > 0) {
            g.fill(x, y + height - rows, x + Layout.SLOT_INNER_WIDTH, y + height, ThemeManager.colors().cooldownVeil());
        }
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
    private static void frames(GuiGraphics g, Layout l, HudState.Skills skills) {
        for (int i = 0; i < Layout.SKILLS; i++) {
            if (skills.filled(i)) {
                int color = frameColor(skills.slots().get(i));
                g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
                ThemeDraw.blit(g, ThemeManager.part(ThemePart.SKILL_FRAME), l.skillX(i), l.skillY());
                g.setColor(1f, 1f, 1f, 1f);
            } else {
                ThemeDraw.blit(g, ThemeManager.part(ThemePart.SKILL_FRAME_EMPTY), l.skillX(i), l.skillY());
            }
        }
    }

    /** What the frames have beyond their places, tinted like the frames; drawn before every icon ({@code BeltRenderer.belt}). */
    static void overhangs(GuiGraphics g, Layout l, HudState.Skills skills) {
        Graphic frame = ThemeManager.part(ThemePart.SKILL_FRAME);
        Graphic empty = ThemeManager.part(ThemePart.SKILL_FRAME_EMPTY);
        if ((frame == null || !frame.oversized()) && (empty == null || !empty.oversized())) {
            return;
        }
        blend();
        for (int i = 0; i < Layout.SKILLS; i++) {
            if (skills.filled(i)) {
                int color = frameColor(skills.slots().get(i));
                g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
                ThemeDraw.overhang(g, frame, l.skillX(i), l.skillY(), ThemeDraw.Clip.NONE);
                g.setColor(1f, 1f, 1f, 1f);
            } else {
                ThemeDraw.overhang(g, empty, l.skillX(i), l.skillY(), ThemeDraw.Clip.NONE);
            }
        }
    }

    /** Cooldown in the middle, charges in the upper left and key in the lower right corner; all stay inside the icon with their outline. */
    private static void texts(GuiGraphics g, Layout l, int i, HudState.Skills.Slot slot) {
        int x = l.skillIconX(i);
        int y = l.skillIconY();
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
