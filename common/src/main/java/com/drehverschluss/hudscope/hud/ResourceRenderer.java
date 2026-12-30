package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.hud.belt.BeltStyle;
import com.drehverschluss.hudscope.hud.belt.RollRenderer;
import com.drehverschluss.hudscope.hud.effect.EffectRenderer;
import com.drehverschluss.hudscope.state.HudState;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;

/**
 * The class resources next to the cast bar: the icon of the effect with the number of stacks (gold at the maximum), optionally
 * the remaining seconds. Several stand side by side in the order of the config; one that does not fit any more is shown above the
 * orbs with the other effects ({@link #fitting}). They fade like the cast bar.
 */
public final class ResourceRenderer {
    /** Minecraft's font draws a text with almost no alpha opaque. */
    private static final int MIN_TEXT_ALPHA = 10;
    private static final int TICKS_PER_SECOND = 20;

    /** What is shown, also while it fades out (with its last values), in the order of the config. */
    private static final List<Shown> SHOWN = new ArrayList<>();
    private static long lastFrame;

    private ResourceRenderer() {}

    private static final class Shown {
        private HudState.Resource resource;
        private float alpha;
        private boolean active;
    }

    /**
     * The resources the player has that fit into their place (detached at most {@link Layout#RESOURCES_DETACHED}); none while it is
     * hidden. The others are shown with the effects.
     */
    public static List<HudState.Resource> fitting(Layout l, HudState s) {
        List<HudState.Resource> fitting = new ArrayList<>();
        if (!l.resourcesShown()) {
            return fitting;
        }
        int x = l.resourceX();
        int end = end(l, s);
        for (HudState.Resource resource : s.resources()) {
            int width = width(resource, EffectRenderer.iconSize(icon(resource)));
            if (x + width <= end && fitting.size() < l.maxResources()) {
                fitting.add(resource);
                x += width + Layout.RESOURCE_GAP;
            }
        }
        return fitting;
    }

    /** What they take of their place, also the ones that fade out; at least one, so its place does not depend on whether there is one. */
    static int drawnWidth(Layout l, HudState s) {
        int least = Layout.EFFECT_ICON + 1;
        if (s == null) {
            return least;
        }
        List<HudState.Resource> all = new ArrayList<>(s.resources());
        for (Shown shown : SHOWN) {
            if (all.stream().noneMatch(resource -> resource.effect().equals(shown.resource.effect()))) {
                all.add(shown.resource);
            }
        }
        int room = end(l, s) - l.resourceX();
        int taken = 0;
        int count = 0;
        for (HudState.Resource resource : all) {
            int width = (count > 0 ? Layout.RESOURCE_GAP : 0) + width(resource, EffectRenderer.iconSize(icon(resource)));
            if (taken + width <= room && count < l.maxResources()) {
                taken += width;
                count++;
            }
        }
        return Math.max(taken, least);
    }

    /** There are resources next to the cast bar in this frame. */
    static boolean visible() {
        return !SHOWN.isEmpty();
    }

    /** @param resources the ones that fit ({@link #fitting}) */
    public static void render(GuiGraphics g, Layout l, HudState s, List<HudState.Resource> resources) {
        update(resources);
        int x = l.resourceX();
        int end = end(l, s);
        int count = 0;
        for (Shown shown : SHOWN) {
            TextureAtlasSprite icon = icon(shown.resource);
            int size = EffectRenderer.iconSize(icon);
            int width = width(shown.resource, size);
            // one that fades out can still take the room
            if (x + width <= end && count++ < l.maxResources()) {
                draw(g, shown, icon, x, l.resourceBottom(), size);
                x += width + Layout.RESOURCE_GAP;
            }
        }
    }

    private static int end(Layout l, HudState s) {
        return l.resourceEnd(s.roll().present(), RollRenderer.keyWidth(s.roll()));
    }

    private static TextureAtlasSprite icon(HudState.Resource resource) {
        return Minecraft.getInstance().getMobEffectTextures().get(resource.effect());
    }

    private static int width(HudState.Resource resource, int iconSize) {
        return iconSize + 1 + (resource.ticksLeft() >= 0 ? Layout.RESOURCE_TEXT_GAP + Layout.RESOURCE_TEXT_WIDTH : 0);
    }

    private static void update(List<HudState.Resource> active) {
        long now = Util.getMillis();
        float elapsed = Math.min(now - lastFrame, 100L);
        lastFrame = now;
        if (active.isEmpty() && SHOWN.isEmpty()) {
            return;
        }
        SHOWN.forEach(shown -> shown.active = false);
        for (HudState.Resource resource : active) {
            Shown shown = find(resource.effect());
            shown.resource = resource;
            shown.active = true;
        }
        SHOWN.sort(Comparator.comparingInt(shown -> shown.resource.order()));
        SHOWN.removeIf(shown -> {
            shown.alpha = shown.active ? Math.min(1f, shown.alpha + elapsed / CastRenderer.FADE_IN_MS) : shown.alpha - elapsed / CastRenderer.FADE_OUT_MS;
            return !shown.active && shown.alpha <= 0f;
        });
    }

    private static Shown find(Holder<MobEffect> effect) {
        for (Shown shown : SHOWN) {
            if (shown.resource.effect().equals(effect)) {
                return shown;
            }
        }
        Shown shown = new Shown();
        SHOWN.add(shown);
        return shown;
    }

    private static void draw(GuiGraphics g, Shown shown, TextureAtlasSprite icon, int x, int bottom, int size) {
        HudState.Resource resource = shown.resource;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(x, bottom - size, 0, size, size, icon, 1f, 1f, 1f, shown.alpha);
        RenderSystem.disableBlend();
        int alpha = Math.round(shown.alpha * 255f);
        if (alpha < MIN_TEXT_ALPHA) {
            return;
        }
        // like the count of an item, one pixel over the corner of the icon
        Font font = Minecraft.getInstance().font;
        String stacks = String.valueOf(resource.stacks());
        int width = font.width(stacks);
        int color = resource.stacks() >= resource.maxStacks() ? BeltStyle.STACKS_FULL_TEXT : ThemeManager.colors().smallText();
        Texts.outlined(g, font, stacks, x + size + 1 - width + width / 2, bottom - Layout.RESOURCE_STACKS_UP, alpha << 24 | ThemeManager.colors().keyText() & 0xFFFFFF| color & 0xFFFFFF);
        if (resource.ticksLeft() >= 0) {
            int textX = x + size + 1 + Layout.RESOURCE_TEXT_GAP;
            g.drawManaged(() -> PixelFont.draw(g, duration(resource.ticksLeft()), textX, bottom - 1 - PixelFont.HEIGHT,
                    alpha << 24 | ThemeManager.colors().keyText() & 0xFFFFFF));
        }
    }

    /** Whole seconds rounded up, from 100 seconds on whole minutes ("2M"). */
    private static String duration(int ticks) {
        int seconds = Mth.positiveCeilDiv(ticks, TICKS_PER_SECOND);
        return seconds < 100 ? String.valueOf(seconds) : Math.min(99, Mth.positiveCeilDiv(seconds, 60)) + "M";
    }
}
