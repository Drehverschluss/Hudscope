package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.state.StateCollector;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the HUD of layout variant A. Phase 2: placeholder shapes from {@link GuiGraphics#fill} with real vanilla values,
 * vanilla items and the vanilla font; the graphics (phase 4), the orb shader (phase 3), skills (phase 5), diamonds,
 * cast bar, class resource (phase 5/6) and effects (phase 7) come later. All positions come from {@link Layout}.
 */
public final class HudRenderer {
    // placeholder colours (ARGB)
    static final int BELT = 0xFF1D1A22;
    static final int BELT_EDGE = 0xFF8A6A3A;
    static final int SLOT_BG = 0xFF15121B;
    static final int SLOT_EDGE = 0xFF3D3646;
    static final int SELECTION = 0xFFE8D9A0;
    static final int SKILL_EMPTY = 0xFF5A5263;
    static final int XP_BG = 0xFF10200F;
    static final int XP = 0xFF7BC96F;
    static final int LEVEL_TEXT = 0xFF80FF20;
    static final int FRAME = 0xFF4A3B28;
    static final int GROOVE_EMPTY = 0xFF1A1512;
    static final int GLASS = 0xFF7D8A94;
    static final int ORB_EMPTY = 0xFF0C0809;
    static final int LIFE = 0xFFB3262E;
    static final int POISONED = 0xFF5A9A2A;
    static final int WITHERED = 0xFF5E5660;
    static final int FROZEN = 0xFF9BD6F0;
    static final int ABSORPTION = 0xFFE8C14A;
    static final int HUNGER = 0xFFD9822B;
    static final int HUNGER_EFFECT = 0xFF7A8B3A;
    static final int SATURATION = 0xFFF2D25C;
    static final int MANA = 0xFF2F6FE0;
    static final int AIR = 0xFFDDEEFF;
    static final int STAMINA = 0xFF6EC3F0;
    static final int STAMINA_DEPLETED = 0xFFD03A30;
    static final int SHIELD = 0xFFA8B0BC;
    static final int SHIELD_TEXT = 0xFF1A1D22;
    static final int PLATE = 0xFF3A3D44;
    static final int PLATE_EDGE = 0xFF6B6F78;
    static final int ANVIL = 0xFF8E939C;
    static final int MEDALLION = 0xFF8A6A3A;
    static final int TEXT = 0xFFFFFFFF;

    private HudRenderer() {}

    /** The own GUI layer. Checks F1, spectator, a missing player and the config itself (vanilla conditions do not apply). */
    public static void render(GuiGraphics g, DeltaTracker deltaTracker) {
        if (!Hud.shouldDraw()) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        HudState s = StateCollector.frame(partialTick);
        if (s == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Layout l = Layout.of(g.guiWidth(), g.guiHeight(), s.skills().rowVisible(), s.creativeLayout());
        g.drawManaged(() -> shapes(g, l, s));
        Player camera = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        items(g, mc.font, l, s, camera, partialTick);
        texts(g, mc.font, l, s);
    }

    // ------------------------------------------------------------------------------------------------ shapes

    private static void shapes(GuiGraphics g, Layout l, HudState s) {
        belt(g, l, s);
        if (!l.creative()) {
            orb(g, l.leftOrbX(), l.orbY(), true, s);
            orb(g, l.rightOrbX(), l.orbY(), false, s);
            // after the orbs: the shield (cx - 126) reaches up to 6 px into the orb frame (r 38), see the phase 2 report
            badges(g, l);
        }
    }

    private static void belt(GuiGraphics g, Layout l, HudState s) {
        int x = l.beltLeft();
        int y = l.beltTop();
        g.fill(x, y, x + Layout.BELT_WIDTH, l.h(), BELT);
        g.fill(x, y, x + Layout.BELT_WIDTH, y + 1, BELT_EDGE);
        g.fill(x, y + 1, x + 1, l.h(), BELT_EDGE);
        g.fill(x + Layout.BELT_WIDTH - 1, y + 1, x + Layout.BELT_WIDTH, l.h(), BELT_EDGE);

        // skill row: 9 empty dashed frames (data in phase 5)
        if (l.skillRow()) {
            for (int i = 0; i < 9; i++) {
                int sx = l.skillX(i);
                g.fill(sx, l.skillY(), sx + Layout.SKILL_SIZE, l.skillY() + Layout.SKILL_SIZE, SLOT_BG);
                Shapes.dashed(g, sx, l.skillY(), Layout.SKILL_SIZE, Layout.SKILL_SIZE, SKILL_EMPTY);
            }
        }

        // XP bar (not in creative)
        if (!l.creative()) {
            g.fill(l.xpX(), l.xpY(), l.xpX() + Layout.XP_WIDTH, l.xpY() + Layout.XP_HEIGHT, XP_BG);
            if (s.xpShown()) {
                int width = Math.round((Layout.XP_WIDTH - 2) * Mth.clamp(s.xpProgress(), 0f, 1f));
                g.fill(l.xpX() + 1, l.xpY() + 1, l.xpX() + 1 + width, l.xpY() + Layout.XP_HEIGHT - 1, XP);
            }
        }

        // hotbar with slot frames and the selection frame
        g.fill(l.hotbarX(), l.hotbarY(), l.hotbarX() + Layout.HOTBAR_WIDTH, l.hotbarY() + Layout.HOTBAR_HEIGHT, SLOT_BG);
        Shapes.outline(g, l.hotbarX(), l.hotbarY(), Layout.HOTBAR_WIDTH, Layout.HOTBAR_HEIGHT, SLOT_EDGE);
        for (int i = 0; i < 9; i++) {
            Shapes.outline(g, l.hotbarItemX(i) - 2, l.hotbarItemY() - 2, 20, 20, SLOT_EDGE);
        }
        int sel = Mth.clamp(s.selected(), 0, 8);
        Shapes.outline(g, l.selectionX(sel), l.selectionY(), Layout.SELECTION_SIZE, Layout.SELECTION_SIZE, SELECTION);
        Shapes.outline(g, l.selectionX(sel) + 1, l.selectionY() + 1, Layout.SELECTION_SIZE - 2, Layout.SELECTION_SIZE - 2, SELECTION);

        // offhand slot (always shown)
        g.fill(l.offhandX(), l.offhandY(), l.offhandX() + Layout.OFFHAND_SIZE, l.offhandY() + Layout.OFFHAND_SIZE, SLOT_BG);
        Shapes.outline(g, l.offhandX(), l.offhandY(), Layout.OFFHAND_SIZE, Layout.OFFHAND_SIZE, SLOT_EDGE);
    }

    /** Armor shield, toughness plate with an anvil block, level medallion (not in creative). */
    private static void badges(GuiGraphics g, Layout l) {
        g.fill(l.shieldX(), l.shieldY(), l.shieldX() + Layout.SHIELD_WIDTH, l.shieldY() + Layout.SHIELD_HEIGHT - 3, SHIELD);
        g.fill(l.shieldX() + 2, l.shieldY() + Layout.SHIELD_HEIGHT - 3, l.shieldX() + Layout.SHIELD_WIDTH - 2, l.shieldY() + Layout.SHIELD_HEIGHT - 1, SHIELD);
        g.fill(l.shieldX() + 5, l.shieldY() + Layout.SHIELD_HEIGHT - 1, l.shieldX() + Layout.SHIELD_WIDTH - 5, l.shieldY() + Layout.SHIELD_HEIGHT, SHIELD);
        g.fill(l.toughnessX(), l.toughnessY(), l.toughnessX() + Layout.TOUGHNESS_WIDTH, l.toughnessY() + Layout.TOUGHNESS_HEIGHT, PLATE);
        Shapes.outline(g, l.toughnessX(), l.toughnessY(), Layout.TOUGHNESS_WIDTH, Layout.TOUGHNESS_HEIGHT, PLATE_EDGE);
        g.fill(l.toughnessX() + 2, l.toughnessY() + 3, l.toughnessX() + 8, l.toughnessY() + 5, ANVIL);
        g.fill(l.toughnessX() + 4, l.toughnessY() + 5, l.toughnessX() + 6, l.toughnessY() + 7, ANVIL);
        g.fill(l.toughnessX() + 3, l.toughnessY() + 7, l.toughnessX() + 7, l.toughnessY() + 8, ANVIL);
        int mx = l.medallionX() + Layout.MEDALLION_SIZE / 2;
        int my = l.medallionY() + Layout.MEDALLION_SIZE / 2;
        Shapes.disc(g, mx, my, Layout.MEDALLION_SIZE / 2, MEDALLION);
        Shapes.disc(g, mx, my, Layout.MEDALLION_SIZE / 2 - 2, SLOT_BG);
    }

    /**
     * Placeholder orb: frame disc, groove on the outer half, glass rim, liquid from the bottom.
     * Left: health (absorption on top, colour by heart kind); groove = hunger when a mana mod fills the right orb.
     * Right: mana, or hunger without a mana mod (the hunger groove on the left is then empty); groove = air when vanilla
     * would show it, else stamina, else dark.
     */
    private static void orb(GuiGraphics g, int cx, int cy, boolean left, HudState s) {
        Shapes.disc(g, cx, cy, Layout.ORB_FRAME_RADIUS, FRAME);
        if (left) {
            float hunger = s.mana().present() ? s.food() / 20f : 0f;
            Shapes.halfRing(g, cx, cy, Layout.GROOVE_INNER_RADIUS, Layout.GROOVE_OUTER_RADIUS, true, hunger,
                    s.hungerEffect() ? HUNGER_EFFECT : HUNGER, GROOVE_EMPTY);
        } else {
            float level = 0f;
            int color = AIR;
            if (s.airShown()) {
                level = s.air() / Math.max(1f, s.maxAir());
            } else if (s.stamina().present()) {
                level = s.stamina().current() / Math.max(1f, s.stamina().max());
                color = s.stamina().depleted() ? STAMINA_DEPLETED : STAMINA;
            }
            Shapes.halfRing(g, cx, cy, Layout.GROOVE_INNER_RADIUS, Layout.GROOVE_OUTER_RADIUS, false, level, color, GROOVE_EMPTY);
        }
        Shapes.ring(g, cx, cy, Layout.ORB_FILL_RADIUS, Layout.ORB_GLASS_RADIUS, GLASS);

        int r = Layout.ORB_FILL_RADIUS;
        if (left) {
            float max = Math.max(1f, s.maxHealth());
            float health = s.health() / max;
            Shapes.liquid(g, cx, cy, r, health, lifeColor(s.heart()), ORB_EMPTY);
            if (s.absorption() > 0) {
                Shapes.band(g, cx, cy, r, health, health + s.absorption() / max, ABSORPTION);
            }
        } else if (s.mana().present()) {
            Shapes.liquid(g, cx, cy, r, s.mana().current() / Math.max(1f, s.mana().max()), MANA, ORB_EMPTY);
        } else {
            Shapes.liquid(g, cx, cy, r, s.food() / 20f, s.hungerEffect() ? HUNGER_EFFECT : HUNGER, ORB_EMPTY);
            // saturation as a thin line at its level (AppleSkin-style detail comes in phase 3/6)
            if (s.saturation() > 0) {
                float sat = Math.min(1f, s.saturation() / 20f);
                Shapes.band(g, cx, cy, r, sat - 1f / (2 * r), sat, SATURATION);
            }
        }
    }

    static int lifeColor(HudState.HeartKind heart) {
        return switch (heart) {
            case POISONED -> POISONED;
            case WITHERED -> WITHERED;
            case FROZEN -> FROZEN;
            case NORMAL -> LIFE;
        };
    }

    // ------------------------------------------------------------------------------------------------ items

    /** Hotbar and offhand with vanilla items, count, durability, cooldown veil and the pop animation (as vanilla). */
    private static void items(GuiGraphics g, Font font, Layout l, HudState s, Player player, float partialTick) {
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

    // ------------------------------------------------------------------------------------------------ texts

    /** Numbers with the vanilla font for now (pixel digits in a later phase). */
    private static void texts(GuiGraphics g, Font font, Layout l, HudState s) {
        if (l.creative()) {
            return;
        }
        String health = Mth.ceil(s.health()) + "/" + Mth.ceil(s.maxHealth());
        if (s.absorption() > 0) {
            Shapes.centered(g, font, health, l.leftOrbX(), l.orbY() - 9, TEXT);
            Shapes.centered(g, font, "+" + Mth.ceil(s.absorption()), l.leftOrbX(), l.orbY() + 1, ABSORPTION);
        } else {
            Shapes.centered(g, font, health, l.leftOrbX(), l.orbY() - 4, TEXT);
        }
        String right = s.mana().present() ? Mth.floor(s.mana().current()) + "/" + Mth.floor(s.mana().max())
                : Mth.ceil(s.food() - 0.001f) + "/20";
        Shapes.centered(g, font, right, l.rightOrbX(), l.orbY() - 4, TEXT);

        Shapes.centered(g, font, String.valueOf(s.armor()), l.shieldX() + (Layout.SHIELD_WIDTH + 1) / 2, l.shieldY() + 4, SHIELD_TEXT);
        String toughness = String.valueOf(Mth.floor(s.toughness()));
        g.drawString(font, toughness, l.toughnessX() + Layout.TOUGHNESS_WIDTH - 1 - font.width(toughness), l.toughnessY() + 2, TEXT, true);
        Shapes.centered(g, font, String.valueOf(s.xpLevel()), l.medallionX() + Layout.MEDALLION_SIZE / 2, l.medallionY() + 6, LEVEL_TEXT);
    }
}
