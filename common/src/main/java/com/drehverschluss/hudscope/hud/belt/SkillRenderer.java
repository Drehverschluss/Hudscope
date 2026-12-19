package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.SkillSource;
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
 * Draws the content of the skill row. Order: icons → bright edge of the spell being cast and cooldown veils → frames
 * (their rivets reach into the corners of the inside) → what the theme wants in front of them → cooldown numbers and keys. While the keys go to the hotbar, the filled
 * slots are dark and have no keys.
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
        float light = skills.bypassed() ? BeltStyle.BYPASSED : 1f;
        g.setColor(light, light, light, 1f);
        for (int i = 0; i < count; i++) {
            ResourceLocation icon = slots.get(i).icon();
            if (icon != null) {
                g.blit(icon, l.skillIconX(i), l.skillIconY(), 0f, 0f, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE);
            }
        }
        g.setColor(1f, 1f, 1f, 1f);
        if (count > 0) {
            g.drawManaged(() -> {
                SkillSource source = HudSources.skills();
                for (int i = 0; i < count; i++) {
                    int x = l.skillX(i) + Layout.SLOT_INNER_X;
                    int y = l.skillY() + Layout.SLOT_INNER_Y;
                    if (skills.casting(i)) {
                        g.renderOutline(x, y, Layout.SLOT_INNER_WIDTH, Layout.SLOT_INNER_HEIGHT, frameColor(skills, i));
                    }
                    veil(g, x, y, source.cooldown(skills, i, partialTick));
                }
            });
            blend();
        }
        frames(g, l, skills, count);
        inFront.run();
        if (count > 0) {
            g.drawManaged(() -> {
                for (int i = 0; i < count; i++) {
                    texts(g, l, i, slots.get(i), !skills.bypassed() && HudscopeConfig.showKeys());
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
    private static int frameColor(HudState.Skills skills, int slot) {
        int color = BeltStyle.skillFrame(skills.slots().get(slot).origin());
        if (skills.bypassed()) {
            return BeltStyle.mix(0, color, BeltStyle.BYPASSED);
        }
        return skills.casting(slot) ? BeltStyle.mix(color, 0xFFFFFF, BeltStyle.CASTING_LIGHT) : color;
    }

    /** Filled slots get the frame in the colour of the origin, free ones the dashed frame. */
    private static void frames(GuiGraphics g, Layout l, HudState.Skills skills, int count) {
        for (int i = 0; i < Layout.SKILLS; i++) {
            if (i < count) {
                int color = frameColor(skills, i);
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
        int count = Math.min(skills.slots().size(), Layout.SKILLS);
        Graphic frame = ThemeManager.part(ThemePart.SKILL_FRAME);
        Graphic empty = ThemeManager.part(ThemePart.SKILL_FRAME_EMPTY);
        if ((frame == null || !frame.oversized()) && (empty == null || !empty.oversized())) {
            return;
        }
        blend();
        for (int i = 0; i < Layout.SKILLS; i++) {
            if (i < count) {
                int color = frameColor(skills, i);
                g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
                ThemeDraw.overhang(g, frame, l.skillX(i), l.skillY(), ThemeDraw.Clip.NONE);
                g.setColor(1f, 1f, 1f, 1f);
            } else {
                ThemeDraw.overhang(g, empty, l.skillX(i), l.skillY(), ThemeDraw.Clip.NONE);
            }
        }
    }

    /** Cooldown in the middle, key in the lower right corner; both stay inside the icon with their outline. */
    private static void texts(GuiGraphics g, Layout l, int i, HudState.Skills.Slot slot, boolean key) {
        int x = l.skillIconX(i);
        int y = l.skillIconY();
        if (slot.cooldownTicks() > 0 && HudscopeConfig.showCooldownNumbers()) {
            String text = cooldownText(slot.cooldownTicks());
            PixelFont.draw(g, text, x + (ICON_SIZE - PixelFont.width(text)) / 2, y + Layout.COOLDOWN_TEXT_Y, BeltStyle.COOLDOWN_TEXT);
        }
        if (!slot.key().isEmpty() && key) {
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
