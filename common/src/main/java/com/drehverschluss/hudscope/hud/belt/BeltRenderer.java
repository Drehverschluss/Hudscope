package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.Texts;
import com.drehverschluss.hudscope.state.HudState;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the belt. The 18 slots, the offhand slot and the XP groove are part of the belt graphic; on top come the skill
 * frames, the fill of the XP groove and the selection frame ({@link #belt}, below the orb frames), the armor shield and
 * the level medallion ({@link #badges}), the items ({@link #items}) and the attack indicator ({@link #attackIndicator}).
 * All positions come from {@link Layout}, all colours from {@link BeltStyle}.
 */
public final class BeltRenderer {
    public static final ResourceLocation BELT = sprite("belt");
    public static final ResourceLocation BELT_FLAT = sprite("belt_flat");
    /** Frame and rivets of a skill slot in grey, tinted with the colour of the spell's origin. */
    public static final ResourceLocation SKILL_FRAME = sprite("skill_frame");
    public static final ResourceLocation SKILL_FRAME_EMPTY = sprite("skill_frame_empty");
    public static final ResourceLocation SELECTION = sprite("hotbar_selection");
    public static final ResourceLocation SHIELD = sprite("armor_shield");
    /** The same shield in dark steel: covers the shield from below, the more the higher the armor toughness. */
    public static final ResourceLocation SHIELD_TOUGH = sprite("armor_shield_tough");
    public static final ResourceLocation MEDALLION = sprite("level_medallion");

    private static final ResourceLocation ATTACK_BACKGROUND = ResourceLocation.withDefaultNamespace("hud/hotbar_attack_indicator_background");
    private static final ResourceLocation ATTACK_PROGRESS = ResourceLocation.withDefaultNamespace("hud/hotbar_attack_indicator_progress");

    private BeltRenderer() {}

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/" + name);
    }

    // ------------------------------------------------------------------------------------------------ belt

    /** Belt graphic, skill frames, fill of the XP groove, selection frame. */
    public static void belt(GuiGraphics g, Layout l, HudState s) {
        blend();
        g.blitSprite(l.skillRow() ? BELT : BELT_FLAT, l.beltLeft(), l.beltTop(), Layout.BELT_WIDTH, l.beltHeight());
        if (l.skillRow()) {
            skillFrames(g, l, s.skills().slots());
        }
        groove(g, l, s);
        blend();
        g.blitSprite(SELECTION, l.selectionX(Mth.clamp(s.selected(), 0, 8)), l.selectionY(), Layout.SELECTION_WIDTH, Layout.SELECTION_HEIGHT);
        RenderSystem.disableBlend();
    }

    /** Filled slots get the frame in the colour of the origin, free ones the dashed frame. */
    private static void skillFrames(GuiGraphics g, Layout l, List<HudState.Skills.Slot> slots) {
        for (int i = 0; i < 9; i++) {
            if (i < slots.size()) {
                int color = BeltStyle.skillFrame(slots.get(i).origin());
                g.setColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1f);
                g.blitSprite(SKILL_FRAME, l.skillX(i), l.skillY(), Layout.SLOT_WIDTH, Layout.SLOT_HEIGHT);
                g.setColor(1f, 1f, 1f, 1f);
            } else {
                g.blitSprite(SKILL_FRAME_EMPTY, l.skillX(i), l.skillY(), Layout.SLOT_WIDTH, Layout.SLOT_HEIGHT);
            }
        }
    }

    /** XP, or the jump strength while riding a mount that can jump (also in creative, as vanilla). */
    private static void groove(GuiGraphics g, Layout l, HudState s) {
        HudState.Vehicle vehicle = s.vehicle();
        if (vehicle.jumpShown()) {
            if (vehicle.jumpCooldown()) {
                grooveFill(g, l, 1f, BeltStyle.JUMP_COOLDOWN_LIGHT, BeltStyle.JUMP_COOLDOWN);
            } else {
                grooveFill(g, l, vehicle.jumpScale(), BeltStyle.JUMP_LIGHT, BeltStyle.JUMP);
            }
        } else if (s.xpShown() && !l.creative()) {
            grooveFill(g, l, s.xpProgress(), BeltStyle.XP_LIGHT, BeltStyle.XP);
        }
    }

    private static void grooveFill(GuiGraphics g, Layout l, float level, int light, int color) {
        int width = Math.round(Layout.XP_WIDTH * Mth.clamp(level, 0f, 1f));
        if (width > 0) {
            int x = l.xpX();
            int y = l.xpY();
            g.drawManaged(() -> {
                g.fill(x, y, x + width, y + 1, light);
                g.fill(x, y + 1, x + width, y + Layout.XP_HEIGHT, color);
            });
        }
    }

    // ------------------------------------------------------------------------------------------------ badges

    /** Armor shield with toughness and number, level medallion with number (not in creative). */
    public static void badges(GuiGraphics g, Font font, Layout l, HudState s) {
        blend();
        g.blitSprite(SHIELD, l.shieldX(), l.shieldY(), Layout.SHIELD_WIDTH, Layout.SHIELD_HEIGHT);
        int dark = toughnessRows(s.toughness(), HudscopeConfig.toughnessFull());
        if (dark > 0) {
            int skip = Layout.SHIELD_HEIGHT - dark;
            g.blitSprite(SHIELD_TOUGH, Layout.SHIELD_WIDTH, Layout.SHIELD_HEIGHT, 0, skip, l.shieldX(), l.shieldY() + skip, Layout.SHIELD_WIDTH, dark);
        }
        g.blitSprite(MEDALLION, l.medallionX(), l.medallionY(), Layout.MEDALLION_SIZE, Layout.MEDALLION_SIZE);
        RenderSystem.disableBlend();

        Texts.outlined(g, font, String.valueOf(s.armor()), l.shieldX() + Layout.SHIELD_WIDTH / 2, l.shieldY() + Layout.SHIELD_TEXT_Y, BeltStyle.ARMOR_TEXT);
        // vanilla hides the level together with the XP bar on a mount that can jump
        if (!s.vehicle().jumpShown()) {
            Texts.outlined(g, font, String.valueOf(s.xpLevel()), l.medallionX() + Layout.MEDALLION_SIZE / 2, l.medallionY() + Layout.MEDALLION_TEXT_Y,
                    BeltStyle.LEVEL_TEXT);
        }
    }

    /** Dark rows of the shield from below: all 36 at {@code full} armor toughness and above. */
    static int toughnessRows(float toughness, int full) {
        return Math.round(Layout.SHIELD_HEIGHT * Mth.clamp(toughness / full, 0f, 1f));
    }

    // ------------------------------------------------------------------------------------------------ items

    /** Hotbar and offhand with vanilla items, count, durability, cooldown veil and the pop animation (as vanilla). */
    public static void items(GuiGraphics g, Font font, Layout l, HudState s, Player player, float partialTick) {
        int seed = 1;
        for (int i = 0; i < 9 && i < s.hotbar().size(); i++) {
            slot(g, font, l.hotbarItemX(i), l.hotbarItemY(), player, s.hotbar().get(i), seed++, partialTick);
        }
        slot(g, font, l.offhandItemX(), l.offhandItemY(), player, s.offhand(), seed, partialTick);
    }

    /** Vanilla {@code Gui.renderSlot} (private there). */
    private static void slot(GuiGraphics g, Font font, int x, int y, Player player, ItemStack stack, int seed, float partialTick) {
        if (stack.isEmpty()) {
            return;
        }
        float pop = stack.getPopTime() - partialTick;
        if (pop > 0f) {
            float scale = 1f + pop / 5f;
            g.pose().pushPose();
            g.pose().translate(x + 8, y + 12, 0f);
            g.pose().scale(1f / scale, (scale + 1f) / 2f, 1f);
            g.pose().translate(-(x + 8), -(y + 12), 0f);
        }
        g.renderItem(player, stack, x, y, seed);
        if (pop > 0f) {
            g.pose().popPose();
        }
        g.renderItemDecorations(font, stack, x, y);
    }

    // ------------------------------------------------------------------------------------------------ attack indicator

    /** The vanilla attack indicator of the hotbar (option "Attack Indicator: Hotbar"), while the attack recharges. */
    public static void attackIndicator(GuiGraphics g, Layout l) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.attackIndicator().get() != AttackIndicatorStatus.HOTBAR) {
            return;
        }
        float strength = mc.player.getAttackStrengthScale(0f);
        if (strength >= 1f) {
            return;
        }
        int size = Layout.ATTACK_SIZE;
        int rows = (int) (strength * 19f);
        blend();
        g.blitSprite(ATTACK_BACKGROUND, l.attackX(), l.attackY(), size, size);
        if (rows > 0) {
            g.blitSprite(ATTACK_PROGRESS, size, size, 0, size - rows, l.attackX(), l.attackY() + size - rows, size, rows);
        }
        RenderSystem.disableBlend();
    }

    private static void blend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
