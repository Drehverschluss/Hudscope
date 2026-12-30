package com.drehverschluss.hudscope.hud.effect;

import com.drehverschluss.hudscope.config.EffectTime;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.HudScale;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.PartTint;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.hud.belt.BeltStyle;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ScaledTexture;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import com.drehverschluss.hudscope.state.SampleEffects;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import org.joml.Matrix4f;

/**
 * The status effects: icon, level (from II on) in its upper right corner, remaining time as text or bar, optionally a frame in the
 * colour of the effect category. Which effect has which place: {@link EffectPlaces}, where the places are: {@link EffectBlock}. A mod
 * that draws the icon itself ({@code IClientMobEffectExtensions.renderGuiIcon}) also decides about the number on it.
 * <p>
 * Order: frames → icons → coloured edges (their rivets reach into the corners of the inside) → bars and texts.
 */
public final class EffectRenderer {
    /** Vanilla: effects blink during their last 10 seconds. */
    private static final int BLINK_TICKS = 200;
    /** Icons of effects from beacons and conduits. */
    private static final float AMBIENT_ALPHA = 0.6f;
    private static final float MOVE_MS = 150f;
    private static final int TICKS_PER_SECOND = 20;
    private static final int MAX_HOURS = 99;

    private static final EffectPlaces LEFT = new EffectPlaces();
    private static final EffectPlaces RIGHT = new EffectPlaces();
    /** Places of the example effects, so the ones of the player keep theirs. */
    private static final EffectPlaces SAMPLE_LEFT = new EffectPlaces();
    private static final EffectPlaces SAMPLE_RIGHT = new EffectPlaces();
    private static Object connection;

    private EffectRenderer() {}

    /** An effect in this frame. {@code (x, y)}: corner of the icon, 18 px; {@code color}: of its category. */
    private record Shown(EffectPlaces.Entry entry, int x, int y, float fade, int color, boolean rowStart) {}

    /** A rectangle of a texture: an icon of the effect atlas or a frame of the theme (its edge and rivets in grey are tinted). */
    private record Quad(ResourceLocation texture, float u0, float v0, float u1, float v1, int x, int y, int width, int height, int color, float alpha) {
        static Quad of(TextureAtlasSprite sprite, int x, int y, int size, int color, float alpha) {
            return new Quad(sprite.atlasLocation(), sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(), x, y, size, size, color, alpha);
        }
    }

    private record Text(String text, int x, int y, int color) {}

    private record Bar(int x, int y, int width, int color, int opacity) {}

    /**
     * What the effects of each side covered in the last frame, in HUD pixels: left edge, top, right edge; null: nothing. For other
     * displays in the lower right corner that have to move up (Cold Sweat's food effects).
     */
    private static volatile int[][] boxes = new int[2][];

    public static int[][] boxes() {
        return boxes;
    }

    /** What each side shows in this frame ({@link #update}). */
    private static List<Shown> leftShown = List.of();
    private static List<Shown> rightShown = List.of();
    private static List<Text> leftTexts = List.of();
    private static List<Text> rightTexts = List.of();
    /** Where; null: the side is hidden in the layout. */
    private static EffectBlock leftBlock;
    private static EffectBlock rightBlock;

    /**
     * Every frame before the HUD is drawn: the places of the effects of both sides.
     *
     * @param elsewhere effects that are shown as class resources in this frame
     */
    public static void update(Layout l, HudScale scale, HudState s, Set<Holder<MobEffect>> elsewhere) {
        Object current = Minecraft.getInstance().getConnection();
        if (current != connection) {
            connection = current;
            LEFT.clear();
            RIGHT.clear();
        }
        boolean samples = SampleEffects.on();
        if (!samples) {
            SAMPLE_LEFT.clear();
            SAMPLE_RIGHT.clear();
        }
        long now = Util.getMillis();
        leftShown = new ArrayList<>();
        rightShown = new ArrayList<>();
        leftTexts = new ArrayList<>();
        rightTexts = new ArrayList<>();
        leftBlock = EffectBlock.of(true, scale, l);
        rightBlock = EffectBlock.of(false, scale, l);
        side(leftBlock, samples ? SAMPLE_LEFT : LEFT, effects(s, true, elsewhere), now, leftShown, leftTexts);
        side(rightBlock, samples ? SAMPLE_RIGHT : RIGHT, effects(s, false, elsewhere), now, rightShown, rightTexts);
        boxes = new int[][] {real(box(leftShown), leftBlock), real(box(rightShown), rightBlock)};
    }

    private static int[] real(int[] box, EffectBlock block) {
        if (box == null || block == null || block.space().plain()) {
            return box;
        }
        HudLayout.Rect r = block.space().real(box[0], box[1], box[2] - box[0], 1);
        return new int[] {r.x(), r.y(), r.right()};
    }

    /** Draws the block of one side with its size ({@link #update} first). Returns whether a mod drew an icon itself (it may be an item). */
    public static boolean draw(GuiGraphics g, boolean left) {
        boolean tint = PartTint.begin(g, left ? HudPart.GOOD_EFFECTS : HudPart.BAD_EFFECTS);
        EffectBlock block = left ? leftBlock : rightBlock;
        boolean plain = block == null || block.space().plain();
        if (!plain) {
            float size = (float) block.space().scale();
            g.pose().pushPose();
            g.pose().translate(block.space().x(), block.space().y(), 0);
            g.pose().scale(size, size, size);
        }
        boolean byMod = drawSide(g, left ? leftShown : rightShown, left ? leftTexts : rightTexts);
        if (!plain) {
            g.pose().popPose();
        }
        PartTint.end(g, tint);
        return byMod;
    }

    private static boolean drawSide(GuiGraphics g, List<Shown> shown, List<Text> texts) {
        if (shown.isEmpty() && texts.isEmpty()) {
            return false;
        }
        boolean framed = EffectBlock.framed();
        if (framed) {
            frames(g, shown, ThemePart.EFFECT_FRAME);
        }
        Set<Shown> drawnByMod = icons(g, shown);
        if (framed) {
            frames(g, shown, ThemePart.EFFECT_FRAME_TINT);
        }
        RenderSystem.disableBlend();

        List<Bar> bars = new ArrayList<>();
        boolean besideWide = false;
        for (Shown effect : shown) {
            if (!drawnByMod.contains(effect)) {
                level(effect, texts);
            }
            if (effect.entry.effect.ticksLeft() < 0 || HudscopeConfig.effectTime() == EffectTime.NONE) {
                besideWide = false;
            } else if (HudscopeConfig.effectTime() == EffectTime.BAR) {
                bars.add(bar(effect, framed));
            } else {
                besideWide = time(effect, framed, besideWide && !effect.rowStart, texts);
            }
        }
        g.drawManaged(() -> {
            bars.forEach(bar -> draw(g, bar, framed));
            texts.forEach(t -> PixelFont.draw(g, t.text, t.x, t.y, t.color));
        });
        return !drawnByMod.isEmpty();
    }

    private static int[] box(List<Shown> side) {
        if (side.isEmpty()) {
            return null;
        }
        int size = EffectBlock.pitch();
        int x0 = Integer.MAX_VALUE;
        int y0 = Integer.MAX_VALUE;
        int x1 = Integer.MIN_VALUE;
        for (Shown effect : side) {
            x0 = Math.min(x0, effect.x - EffectBlock.insetX());
            y0 = Math.min(y0, effect.y - EffectBlock.insetY());
            x1 = Math.max(x1, effect.x - EffectBlock.insetX() + size);
        }
        return new int[]{x0, y0, x1};
    }

    private static List<HudState.Effect> effects(HudState s, boolean left, Set<Holder<MobEffect>> elsewhere) {
        List<HudState.Effect> effects = new ArrayList<>();
        for (HudState.Effect effect : s.effects()) {
            if (effect.left() == left && !elsewhere.contains(effect.effect())) {
                effects.add(effect);
            }
        }
        return effects;
    }

    /** @param block null: the block is hidden in the layout */
    private static void side(EffectBlock block, EffectPlaces places, List<HudState.Effect> effects, long now, List<Shown> shown, List<Text> texts) {
        if (block == null) {
            places.clear();
            return;
        }
        places.update(effects, block.capacity(), now);
        int insetX = EffectBlock.insetX();
        int insetY = EffectBlock.insetY();
        // also after a free place the time beside it is not wide
        boolean afterGap = true;
        for (int i = 0; i < places.places().size(); i++) {
            EffectPlaces.Entry entry = places.places().get(i);
            if (entry.active()) {
                shown.add(place(entry, i, block, insetX, insetY, now, afterGap || i % block.columns() == 0));
            }
            afterGap = !entry.active();
        }
        if (places.waiting() > 0) {
            String more = "+" + places.waiting();
            int last = block.capacity() - 1;
            texts.add(new Text(more, block.x(last) + insetX + (Layout.EFFECT_ICON - PixelFont.width(more)) / 2,
                    block.y(last) + insetY + (Layout.EFFECT_ICON - PixelFont.HEIGHT) / 2, ThemeManager.colors().smallText()));
        }
    }

    private static Shown place(EffectPlaces.Entry entry, int place, EffectBlock block, int insetX, int insetY, long now, boolean rowStart) {
        if (entry.lastPlace != place) {
            // slides within a row; a new effect, or one that changes the row, fades in
            boolean sameRow = entry.lastPlace >= 0 && block.y(entry.lastPlace) == block.y(place);
            entry.slide = sameRow ? block.x(entry.lastPlace) - block.x(place) : 0;
            entry.movedAt = now;
            entry.lastPlace = place;
        }
        float moved = Math.min(1f, (now - entry.movedAt) / MOVE_MS);
        return new Shown(entry, block.x(place) + insetX + Math.round(entry.slide * (1f - moved)), block.y(place) + insetY,
                entry.slide != 0 ? 1f : moved, BeltStyle.effect(entry.effect.effect().value().getCategory()), rowStart);
    }

    // ------------------------------------------------------------------------------------------------ parts of an effect

    /** @param part the frame or its edge to tint */
    private static void frames(GuiGraphics g, List<Shown> shown, ThemePart part) {
        Graphic frame = ThemeManager.part(part);
        if (frame == null) {
            return;
        }
        // the whole picture, or without decorations only its place
        boolean all = ThemeManager.decorations();
        int c0 = all ? 0 : -frame.x();
        int r0 = all ? 0 : -frame.y();
        int c1 = all ? frame.width() : c0 + Layout.EFFECT_FRAME;
        int r1 = all ? frame.height() : r0 + Layout.EFFECT_FRAME;
        float u0 = (float) c0 / frame.width();
        float u1 = (float) c1 / frame.width();
        float v0 = (float) r0 / frame.height();
        float v1 = (float) r1 / frame.height();
        List<Quad> quads = new ArrayList<>(shown.size());
        for (Shown effect : shown) {
            int x = effect.x - Layout.EFFECT_FRAME_INSET + frame.x() + c0;
            int y = effect.y - Layout.EFFECT_FRAME_INSET + frame.y() + r0;
            quads.add(new Quad(ScaledTexture.texture(frame), u0, v0, u1, v1, x, y, c1 - c0, r1 - r0,
                    part == ThemePart.EFFECT_FRAME ? 0xFFFFFF : effect.entry.effect.ambient() ? BeltStyle.paleEffect(effect.color) : effect.color, effect.fade));
        }
        draw(g, quads);
    }

    /** @return the effects whose mod drew the icon */
    private static Set<Shown> icons(GuiGraphics g, List<Shown> shown) {
        Set<Shown> drawnByMod = new HashSet<>();
        List<Quad> quads = new ArrayList<>(shown.size());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (Shown place : shown) {
            HudState.Effect effect = place.entry.effect;
            float alpha = place.fade * (effect.ambient() ? AMBIENT_ALPHA : blink(effect.ticksLeft()));
            if (ClientServices.HUD.drawEffectIcon(effect.instance(), g, place.x, place.y, alpha)) {
                drawnByMod.add(place);
                continue;
            }
            TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(effect.effect());
            int size = iconSize(sprite);
            int inset = (Layout.EFFECT_ICON - size) / 2;
            quads.add(Quad.of(sprite, place.x + inset, place.y + inset, size, 0xFFFFFF, alpha));
        }
        draw(g, quads);
        return drawnByMod;
    }

    private static int opacity(Shown effect) {
        return Math.round(effect.fade * 255f) << 24;
    }

    private static void level(Shown effect, List<Text> texts) {
        if (effect.entry.effect.level() > 1) {
            String level = String.valueOf(effect.entry.effect.level());
            texts.add(new Text(level, effect.x + Layout.EFFECT_ICON - 1 - PixelFont.width(level), effect.y + 1,
                    opacity(effect) | ThemeManager.colors().effectLevelText() & 0xFFFFFF));
        }
    }

    /**
     * Without frames a time like "12:34" fills the whole width of a place, two white ones side by side read as one number. So the second
     * one is darker.
     *
     * @param besideWide the effect before it in the row has such a time in white
     * @return this one has such a time in white
     */
    private static boolean time(Shown effect, boolean framed, boolean besideWide, List<Text> texts) {
        String time = time(effect.entry.effect.ticksLeft());
        int width = PixelFont.width(time);
        boolean wide = !framed && width >= Layout.EFFECT_ICON - 1;
        boolean darker = wide && besideWide;
        // one free pixel (with frames: the frame) between the icon and the outline
        int y = effect.y + Layout.EFFECT_ICON + (framed ? Layout.EFFECT_FRAME_INSET + EffectBlock.frameEdges().down() : 1) + 1;
        texts.add(new Text(time, effect.x + (Layout.EFFECT_ICON - width) / 2, y,
                opacity(effect) | (darker ? BeltStyle.EFFECT_TIME_DARK_TEXT : ThemeManager.colors().smallText()) & 0xFFFFFF));
        return wide && !darker;
    }

    /** Below the icon, with frames over its lowest rows. */
    private static Bar bar(Shown effect, boolean framed) {
        int width = Mth.clamp(Mth.ceil(Layout.EFFECT_BAR_WIDTH * effect.entry.timeLeft()), 1, Layout.EFFECT_BAR_WIDTH);
        int y = effect.y + Layout.EFFECT_ICON + (framed ? -Layout.EFFECT_BAR_HEIGHT : 1);
        return new Bar(effect.x + (Layout.EFFECT_ICON - Layout.EFFECT_BAR_WIDTH) / 2, y, width, effect.color, opacity(effect));
    }

    private static void draw(GuiGraphics g, Bar bar, boolean framed) {
        int right = bar.x + Layout.EFFECT_BAR_WIDTH;
        int bottom = bar.y + Layout.EFFECT_BAR_HEIGHT;
        int empty = bar.opacity | ThemeManager.colors().effectBarEmpty() & 0xFFFFFF;
        if (framed) {
            g.fill(bar.x, bar.y, right, bottom, empty);
        } else {
            g.fill(bar.x - 1, bar.y - 1, right + 1, bottom + 1, empty);
        }
        g.fill(bar.x, bar.y, bar.x + bar.width, bottom, bar.opacity | bar.color & 0xFFFFFF);
    }

    /**
     * One texture pixel is one HUD pixel: vanilla icons are 18 x 18, those of many mods 16 x 16 (vanilla stretches them). Larger ones
     * are shrunk.
     */
    public static int iconSize(TextureAtlasSprite icon) {
        int width = icon.contents().width();
        return width <= Layout.EFFECT_ICON ? width : width % Layout.EFFECT_ICON == 0 ? Layout.EFFECT_ICON : Layout.RESOURCE_ICON;
    }

    /** Vanilla {@code Gui.renderEffects}: opacity of the icon. */
    static float blink(int ticks) {
        if (ticks < 0 || ticks > BLINK_TICKS) {
            return 1f;
        }
        int second = 10 - ticks / TICKS_PER_SECOND;
        return Mth.clamp(ticks / 10f / 5f * 0.5f, 0f, 0.5f) + Mth.cos(ticks * Mth.PI / 5f) * Mth.clamp(second / 10f * 0.25f, 0f, 0.25f);
    }

    /** Rounded down like in the inventory: "0:45", "12:34", from one hour on "1H05", from ten hours on "12H". */
    static String time(int ticks) {
        int seconds = ticks / TICKS_PER_SECOND;
        int minutes = seconds / 60;
        int hours = minutes / 60;
        if (hours >= 10) {
            return Math.min(hours, MAX_HOURS) + "H";
        }
        return hours > 0 ? hours + "H" + twoDigits(minutes % 60) : minutes + ":" + twoDigits(seconds % 60);
    }

    private static String twoDigits(int number) {
        return number < 10 ? "0" + number : String.valueOf(number);
    }

    /** All squares of a call are in the same texture, so they go out in one draw call. */
    private static void draw(GuiGraphics g, List<Quad> quads) {
        if (quads.isEmpty()) {
            return;
        }
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, quads.getFirst().texture);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (Quad quad : quads) {
            int color = Math.round(Mth.clamp(quad.alpha, 0f, 1f) * 255f) << 24 | quad.color & 0xFFFFFF;
            bb.addVertex(m, quad.x, quad.y, 0f).setUv(quad.u0, quad.v0).setColor(color);
            bb.addVertex(m, quad.x, quad.y + quad.height, 0f).setUv(quad.u0, quad.v1).setColor(color);
            bb.addVertex(m, quad.x + quad.width, quad.y + quad.height, 0f).setUv(quad.u1, quad.v1).setColor(color);
            bb.addVertex(m, quad.x + quad.width, quad.y, 0f).setUv(quad.u1, quad.v0).setColor(color);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }
}
