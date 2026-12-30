package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.RaritySource;
import com.drehverschluss.hudscope.compat.RollSource;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.CastRenderer;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.PartTint;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.hud.Texts;
import com.drehverschluss.hudscope.hud.ThemeDraw;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.Theme;
import com.drehverschluss.hudscope.theme.ThemeAnimation;
import com.drehverschluss.hudscope.theme.ThemeColors;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the belt. The 18 slots, the offhand slot and the XP groove are part of the belt graphic; on top come the skills
 * ({@link SkillRenderer}), the divider over the XP groove ({@link XpRenderer}) or its fill and the selection frame ({@link #belt}), the
 * items ({@link #items}) and the attack indicator ({@link #attackIndicator}). The armor shield ({@link #shield}), the level medallion
 * ({@link #medallion}) and the artifacts ({@link #artifacts}) are parts of their own.
 * All positions come from {@link Layout}, all colours from {@link BeltStyle}.
 */
public final class BeltRenderer {
    private static final ResourceLocation ATTACK_BACKGROUND = ResourceLocation.withDefaultNamespace("hud/hotbar_attack_indicator_background");
    private static final ResourceLocation ATTACK_PROGRESS = ResourceLocation.withDefaultNamespace("hud/hotbar_attack_indicator_progress");

    private BeltRenderer() {}

    // ------------------------------------------------------------------------------------------------ belt

    /** Belt graphic with what moves on it, what the other graphics have beyond their places, divider or fill of the XP groove, skills, selection frame. */
    public static void belt(GuiGraphics g, Layout l, HudState s, float partialTick) {
        blend();
        ThemePart canvas = l.skillRow() ? ThemePart.BELT : ThemePart.BELT_FLAT;
        Graphic belt = ThemeManager.part(canvas);
        ThemeDraw.canvas(g, belt, l.beltLeft(), l.beltTop(), l.beltClip(), 0, belt != null ? belt.height() : 0);
        List<ThemeAnimation> animations = ThemeManager.active().animations(canvas, false);
        if (!animations.isEmpty()) {
            HiddenAnimations.update(l, ThemeManager.active());
            ThemeDraw.animations(g, animations, l.beltLeft(), l.beltTop(), Layout.BELT_WIDTH, l.beltClip(), false, HiddenAnimations::hidden);
        }
        overhangs(g, l, s);
        if (XpRenderer.inMedallion() && !s.vehicle().jumpShown()) {
            XpRenderer.divider(g, l);
            if (!dividerInFront(l)) {
                dividerAnimations(g, l);
            }
        }
        if (l.skillRow()) {
            SkillRenderer.render(g, l, s.skills(), partialTick, () -> overhangsInFront(g, l, s));
        } else {
            overhangsInFront(g, l, s);
        }
        groove(g, l, s);
        blend();
        ThemeDraw.blit(g, ThemeManager.part(ThemePart.HOTBAR_SELECTION), l.selectionX(Mth.clamp(s.selected(), 0, 8)), l.selectionY());
        RenderSystem.disableBlend();
    }

    /**
     * What the graphics on and above the belt have beyond their places (a crown on the divider, gems on the shield ...), right after the
     * belt: behind the places themselves and behind every item, icon and number, also of the neighbouring places. Nothing without
     * decorations, and nothing for graphics as large as their places ("Forge"). The graphics the theme lists in {@code overhangFront} come
     * later ({@link #overhangsInFront}).
     */
    private static void overhangs(GuiGraphics g, Layout l, HudState s) {
        if (!ThemeManager.decorations() || !ThemeManager.active().oversized()) {
            return;
        }
        ThemeDraw.Clip all = ThemeDraw.Clip.NONE;
        if (XpRenderer.inMedallion() && !s.vehicle().jumpShown() && !ThemeManager.active().overhangInFront(XpRenderer.dividerPart(l))) {
            ThemeDraw.overhang(g, ThemeManager.part(XpRenderer.dividerPart(l)), l.dividerX(), l.dividerY(), all);
        }
        if (l.skillRow()) {
            SkillRenderer.overhangs(g, l, s.skills());
            blend();
        }
        if (!ThemeManager.active().overhangInFront(ThemePart.HOTBAR_SELECTION)) {
            ThemeDraw.overhang(g, ThemeManager.part(ThemePart.HOTBAR_SELECTION), l.selectionX(Mth.clamp(s.selected(), 0, 8)), l.selectionY(), all);
        }
        if (HudSources.rarity().active()) {
            Graphic corners = ThemeManager.part(ThemePart.HOTBAR_SOCKET_CORNERS);
            forEachItem(l, s, (stack, x, y, seed) -> ThemeDraw.overhang(g, corners, x - Layout.SOCKET_MARGIN, y - Layout.SOCKET_MARGIN, all));
        }
        // a shield or medallion that is detached or has a layer of its own draws its overhang with its place (shield, medallion)
        if (l.shieldShown() && l.shieldOnBelt()) {
            l.parts().within(g, HudPart.BELT, HudPart.SHIELD, () -> {
                boolean tint = PartTint.begin(g, HudPart.SHIELD);
                ThemeDraw.overhang(g, ThemeManager.part(ThemePart.ARMOR_SHIELD), l.shieldX(), l.shieldY(), all);
                int dark = toughnessRows(s.toughness(), HudscopeConfig.toughnessFull(), Layout.SHIELD_HEIGHT);
                if (dark > 0) {
                    int skip = Layout.SHIELD_HEIGHT - dark;
                    ThemeDraw.overhang(g, ThemeManager.part(ThemePart.ARMOR_SHIELD_TOUGH), l.shieldX(), l.shieldY(),
                            new ThemeDraw.Clip(all.x0(), skip == 0 ? all.y0() : skip, all.x1(), all.y1()));
                }
                PartTint.end(g, tint);
            });
        }
        if (l.medallionShown() && l.medallionOnBelt()) {
            l.parts().within(g, HudPart.BELT, HudPart.MEDALLION, () -> {
                boolean tint = PartTint.begin(g, HudPart.MEDALLION);
                ThemeDraw.overhang(g, ThemeManager.part(ThemePart.LEVEL_MEDALLION), l.medallionX(), l.medallionY(), all);
                PartTint.end(g, tint);
            });
        }
        if (l.castbarOnBelt()) {
            l.parts().within(g, HudPart.BELT, HudPart.CAST_BAR, () -> {
                boolean tint = PartTint.begin(g, HudPart.CAST_BAR);
                CastRenderer.overhang(g, l);
                PartTint.end(g, tint);
            });
        }
        blend();
        // ImmediatelyFast would draw these together with the places of the same graphics, in front of the icons
        g.flush();
    }

    /** What the divider has beyond its place, and with it what moves on it, is drawn in front of the skill frames. */
    private static boolean dividerInFront(Layout l) {
        return ThemeManager.decorations() && ThemeManager.active().overhangInFront(XpRenderer.dividerPart(l));
    }

    /** What moves on the divider, in one piece with what it has beyond its place. */
    private static void dividerAnimations(GuiGraphics g, Layout l) {
        ThemePart part = XpRenderer.dividerPart(l);
        List<ThemeAnimation> animations = ThemeManager.active().animations(part, false);
        if (animations.isEmpty()) {
            return;
        }
        // ImmediatelyFast would draw the divider after them
        g.flush();
        blend();
        ThemeDraw.animations(g, animations, l.dividerX(), l.dividerY(), part.width(), ThemeManager.decorations() ? ThemeDraw.Clip.NONE
                : ThemeDraw.Clip.box(part.width(), part.height()), false, a -> false);
    }

    /**
     * The overhang of the divider and of the selection, if the theme wants it in front ({@code overhangFront}): after the skill frames, before
     * the cooldowns, the keys, the selection itself and the items. What moves on the divider comes with it.
     */
    private static void overhangsInFront(GuiGraphics g, Layout l, HudState s) {
        Theme theme = ThemeManager.active();
        if (!ThemeManager.decorations() || theme.overhangFront().isEmpty()) {
            return;
        }
        // ImmediatelyFast would draw them together with the places of the same graphics, behind the skill frames
        g.flush();
        blend();
        if (XpRenderer.inMedallion() && !s.vehicle().jumpShown() && theme.overhangInFront(XpRenderer.dividerPart(l))) {
            ThemeDraw.overhang(g, theme.part(XpRenderer.dividerPart(l)), l.dividerX(), l.dividerY(), ThemeDraw.Clip.NONE);
            dividerAnimations(g, l);
        }
        if (theme.overhangInFront(ThemePart.HOTBAR_SELECTION)) {
            ThemeDraw.overhang(g, theme.part(ThemePart.HOTBAR_SELECTION), l.selectionX(Mth.clamp(s.selected(), 0, 8)), l.selectionY(), ThemeDraw.Clip.NONE);
        }
        g.flush();
    }

    /** XP ({@code xp.style = BAR}), or the jump strength while riding a mount that can jump (also in creative, as vanilla). */
    private static void groove(GuiGraphics g, Layout l, HudState s) {
        HudState.Vehicle vehicle = s.vehicle();
        if (vehicle.jumpShown()) {
            if (vehicle.jumpCooldown()) {
                grooveFill(g, l, 1f, BeltStyle.JUMP_COOLDOWN_LIGHT, BeltStyle.JUMP_COOLDOWN);
            } else {
                grooveFill(g, l, vehicle.jumpScale(), BeltStyle.JUMP_LIGHT, BeltStyle.JUMP);
            }
        } else if (s.xpShown() && !l.creative() && !XpRenderer.inMedallion()) {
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

    // ------------------------------------------------------------------------------------------------ shield and medallion

    /**
     * Armor shield with the toughness (not in creative, unless hidden), without its number ({@link #armor}). Attached to the belt it draws its
     * place here (the overhang came right after the belt); detached or with a layer of its own it draws overhang and place in one piece.
     */
    public static void shield(GuiGraphics g, Layout l, HudState s) {
        if (!l.shieldShown()) {
            return;
        }
        blend();
        boolean tint = PartTint.begin(g, HudPart.SHIELD);
        Graphic shield = ThemeManager.part(ThemePart.ARMOR_SHIELD);
        Graphic tough = ThemeManager.part(ThemePart.ARMOR_SHIELD_TOUGH);
        // a sprite of the game gets dark over its own rows, not over those of the place
        boolean sprite = tough != null && tough.sprite() != null;
        int rows = sprite ? tough.height() : Layout.SHIELD_HEIGHT;
        int dark = toughnessRows(s.toughness(), HudscopeConfig.toughnessFull(), rows);
        int skip = (sprite ? tough.y() : 0) + rows - dark;
        if (l.shieldOnBelt()) {
            ThemeDraw.blit(g, shield, l.shieldX(), l.shieldY());
            if (dark > 0) {
                ThemeDraw.blitRows(g, tough, l.shieldX(), l.shieldY(), skip, dark);
            }
        } else {
            ThemeDraw.Clip all = whole(shield);
            ThemeDraw.canvas(g, shield, l.shieldX(), l.shieldY(), all, 0, shield != null ? shield.height() : 0);
            if (dark > 0) {
                ThemeDraw.canvas(g, tough, l.shieldX(), l.shieldY(), new ThemeDraw.Clip(all.x0(), skip == 0 ? all.y0() : skip, all.x1(), all.y1()), 0,
                        tough != null ? tough.height() : 0);
            }
        }
        PartTint.end(g, tint);
        RenderSystem.disableBlend();
    }

    /** The number in the shield, with a tint of its own: faded it needs the blending {@link PartTint#begin} switches on. */
    public static void armor(GuiGraphics g, Font font, Layout l, HudState s) {
        if (!l.shieldShown()) {
            return;
        }
        boolean tint = PartTint.begin(g, HudPart.SHIELD);
        Graphic shield = ThemeManager.part(ThemePart.ARMOR_SHIELD);
        // in the middle of a sprite of the game, at its fixed row in a shield
        int textY = shield != null && shield.sprite() != null ? shield.y() + (shield.height() - font.lineHeight + 1) / 2 : Layout.SHIELD_TEXT_Y;
        Texts.outlined(g, font, String.valueOf(s.armor()), l.shieldX() + Layout.SHIELD_WIDTH / 2, l.shieldY() + textY, ThemeManager.colors().armorText());
        PartTint.end(g, tint);
    }

    /**
     * Level medallion with the XP as ring or fill (not in creative, unless hidden), without the {@link #level}; its overhang like that of the
     * {@link #shield}.
     */
    public static void medallion(GuiGraphics g, Layout l, HudState s) {
        if (!l.medallionShown()) {
            return;
        }
        blend();
        boolean tint = PartTint.begin(g, HudPart.MEDALLION);
        Graphic medallion = ThemeManager.part(ThemePart.LEVEL_MEDALLION);
        if (l.medallionOnBelt()) {
            ThemeDraw.blit(g, medallion, l.medallionX(), l.medallionY());
        } else {
            ThemeDraw.canvas(g, medallion, l.medallionX(), l.medallionY(), whole(medallion), 0, medallion != null ? medallion.height() : 0);
        }
        PartTint.end(g, tint);
        RenderSystem.disableBlend();
        if (XpRenderer.inMedallion()) {
            tint = PartTint.begin(g, HudPart.MEDALLION);
            XpRenderer.medallion(g, l, s);
            PartTint.end(g, tint);
        }
    }

    private static ThemeDraw.Clip whole(Graphic graphic) {
        return ThemeDraw.whole(graphic);
    }

    /** The level in the medallion. */
    public static void level(GuiGraphics g, Font font, Layout l, HudState s) {
        // vanilla hides the level together with the XP bar on a mount that can jump; the medallion keeps both
        if (!l.medallionShown() || !XpRenderer.inMedallion() && s.vehicle().jumpShown()) {
            return;
        }
        boolean tint = PartTint.begin(g, HudPart.MEDALLION);
        int level = s.xpLevel();
        String text = String.valueOf(level);
        ThemeColors c = ThemeManager.colors();
        int color = XpRenderer.filled() ? c.levelTextFilled() : c.levelText();
        int outline = XpRenderer.filled() ? c.levelOutlineFilled() : c.textOutline();
        if (level <= Layout.MEDALLION_MAX_LARGE) {
            Texts.outlined(g, font, text, l.medallionX() + Layout.MEDALLION_SIZE / 2, l.medallionY() + Layout.MEDALLION_TEXT_Y, color, outline);
        } else {
            int x = l.medallionX() + (Layout.MEDALLION_SIZE - PixelFont.width(text)) / 2;
            int y = l.medallionY() + (Layout.MEDALLION_SIZE - PixelFont.HEIGHT) / 2;
            g.drawManaged(() -> PixelFont.draw(g, text, x, y, color, outline));
        }
        PartTint.end(g, tint);
    }

    /** Dark rows of the shield from below: all {@code rows} at {@code full} armor toughness and above. */
    static int toughnessRows(float toughness, int full, int rows) {
        return Math.round(rows * Mth.clamp(toughness / full, 0f, 1f));
    }

    // ------------------------------------------------------------------------------------------------ items

    /**
     * Hotbar and offhand with vanilla items, count, durability, cooldown veil and the pop animation (as vanilla). With RarityCore the
     * rarity backgrounds fill the inside of the sockets, below the bronze corners. Returns whether there were any.
     */
    public static boolean items(GuiGraphics g, Font font, Layout l, HudState s, Player player, float partialTick) {
        RaritySource rarity = HudSources.rarity();
        if (rarity.active()) {
            int inner = Layout.SOCKET_INNER_MARGIN;
            forEachItem(l, s, (stack, x, y, seed) -> rarity.background(g, stack, x - inner, y - inner, Layout.SOCKET_INNER));
            // ImmediatelyFast would draw the corners together with the belt, below the backgrounds
            g.flush();
            blend();
            Graphic corners = ThemeManager.part(ThemePart.HOTBAR_SOCKET_CORNERS);
            forEachItem(l, s, (stack, x, y, seed) ->
                    ThemeDraw.blit(g, corners, x - Layout.SOCKET_MARGIN, y - Layout.SOCKET_MARGIN));
            RenderSystem.disableBlend();
        }
        rarity.withoutOwn(() -> forEachItem(l, s, (stack, x, y, seed) -> item(g, font, x, y, player, stack, seed, partialTick)));
        return !s.offhand().isEmpty() || s.hotbar().stream().anyMatch(stack -> !stack.isEmpty());
    }

    @FunctionalInterface
    private interface ItemDrawer {
        void draw(ItemStack stack, int x, int y, int seed);
    }

    /** The filled sockets: hotbar from left to right, then the offhand. */
    private static void forEachItem(Layout l, HudState s, ItemDrawer drawer) {
        for (int i = 0; i < 9 && i < s.hotbar().size(); i++) {
            if (!s.hotbar().get(i).isEmpty()) {
                drawer.draw(s.hotbar().get(i), l.hotbarItemX(i), l.hotbarItemY(), i + 1);
            }
        }
        if (!s.offhand().isEmpty()) {
            drawer.draw(s.offhand(), l.offhandItemX(), l.offhandItemY(), 10);
        }
    }

    /** Vanilla {@code Gui.renderSlot} (private there). */
    private static void item(GuiGraphics g, Font font, int x, int y, Player player, ItemStack stack, int seed, float partialTick) {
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

    /**
     * The vanilla attack indicator of the hotbar (option "Attack Indicator: Hotbar"), while the attack recharges. Above
     * the belt where the place of the roll charges is in its way, whether or not there are any, so it does not jump.
     */
    public static void attackIndicator(GuiGraphics g, Layout l) {
        boolean rolls = hasRolls();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !hotbarAttackIndicator()) {
            return;
        }
        float strength = mc.player.getAttackStrengthScale(0f);
        if (strength >= 1f) {
            return;
        }
        int size = Layout.ATTACK_SIZE;
        int x = l.attackX(rolls);
        int y = l.attackY(rolls);
        int rows = (int) (strength * 19f);
        blend();
        g.blitSprite(ATTACK_BACKGROUND, x, y, size, size);
        if (rows > 0) {
            g.blitSprite(ATTACK_PROGRESS, size, size, 0, size - rows, x, y + size - rows, size, rows);
        }
        RenderSystem.disableBlend();
    }

    /** The attack indicator has to leave the belt and stands on the third place of the artifacts ({@link Layout#attackAbove}). */
    public static boolean attackIndicatorAbove(Layout l) {
        return l.attackAbove(hasRolls());
    }

    private static boolean hasRolls() {
        return HudSources.roll() != RollSource.NONE;
    }

    private static boolean hotbarAttackIndicator() {
        return Minecraft.getInstance().options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR;
    }

    // ------------------------------------------------------------------------------------------------ artifacts

    /**
     * What is drawn in the place of the artifacts (artifacts, or the attack indicator on their third place) from its left to its right
     * edge, for the room of a message on the line of the cast bar; null: nothing there.
     */
    public static int[] artifactsSpan(Layout l, List<ItemStack> artifacts) {
        boolean rolls = hasRolls();
        int places = l.artifactPlaces(hotbarAttackIndicator(), rolls);
        if (places < Layout.ARTIFACTS) {
            int right = l.attackX(rolls) + Layout.ATTACK_SIZE;
            return new int[] {l.artifactsShown() && !artifacts.isEmpty() ? l.artifactX(0) : l.attackX(rolls), right};
        }
        if (artifacts.isEmpty() || !l.artifactsShown()) {
            return null;
        }
        return new int[] {l.artifactX(0), l.artifactX(Math.min(artifacts.size(), places) - 1) + Layout.ARTIFACT_SIZE};
    }

    /**
     * Worn artifacts on cooldown as items with the dark veil of the skills (the white one of vanilla hides them without a slot behind).
     * More than there are places: the last place counts the others. Returns whether there were any.
     */
    public static boolean artifacts(GuiGraphics g, Layout l, List<ItemStack> artifacts, Player player, float partialTick) {
        if (!l.artifactsShown()) {
            return false;
        }
        int places = l.artifactPlaces(hotbarAttackIndicator(), hasRolls());
        int shown = artifacts.size() > places ? places - 1 : artifacts.size();
        for (int i = 0; i < shown; i++) {
            int x = l.artifactX(i);
            int bottom = l.artifactY() + Layout.ARTIFACT_SIZE;
            g.renderItem(player, artifacts.get(i), x, l.artifactY(), i + 1);
            int veil = Mth.ceil(Layout.ARTIFACT_SIZE * player.getCooldowns().getCooldownPercent(artifacts.get(i).getItem(), partialTick));
            g.fill(RenderType.guiOverlay(), x, bottom - veil, x + Layout.ARTIFACT_SIZE, bottom, ThemeManager.colors().cooldownVeil());
        }
        if (shown < artifacts.size()) {
            String more = "+" + (artifacts.size() - shown);
            int x = l.artifactX(shown) + (Layout.ARTIFACT_SIZE - PixelFont.width(more)) / 2;
            int y = l.artifactY() + (Layout.ARTIFACT_SIZE - PixelFont.HEIGHT) / 2;
            g.drawManaged(() -> PixelFont.draw(g, more, x, y, ThemeManager.colors().smallText()));
        }
        return shown > 0;
    }

    private static void blend() {
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }
}
