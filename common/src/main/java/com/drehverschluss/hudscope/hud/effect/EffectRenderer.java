package com.drehverschluss.hudscope.hud.effect;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.HudScale;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.PixelFont;
import com.drehverschluss.hudscope.hud.belt.BeltStyle;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.state.HudState;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffect;
import org.joml.Matrix4f;

/**
 * The status effects above the orbs: icon, level (from II on) in its upper right corner, remaining time below. No frame; the side
 * tells good from bad. Which effect has which place: {@link EffectPlaces}. A mod that draws the icon itself
 * ({@code IClientMobEffectExtensions.renderGuiIcon}) also decides about the number on it.
 */
public final class EffectRenderer {
    /** From this GUI scale on at most {@link #ROWS_AT_LARGE_SCALE} rows. */
    private static final int LARGE_SCALE = 4;
    private static final int ROWS_AT_LARGE_SCALE = 2;

    /** Vanilla: effects blink during their last 10 seconds. */
    private static final int BLINK_TICKS = 200;
    /** Effects of beacons and conduits. */
    private static final float AMBIENT_ALPHA = 0.6f;
    private static final float MOVE_MS = 150f;
    private static final int TICKS_PER_SECOND = 20;
    private static final int MAX_HOURS = 99;

    private static final EffectPlaces LEFT = new EffectPlaces();
    private static final EffectPlaces RIGHT = new EffectPlaces();
    private static Object connection;

    private EffectRenderer() {}

    private record Icon(TextureAtlasSprite sprite, int x, int y, int size, float alpha) {}

    private record Text(String text, int x, int y, int color) {}

    /** @param elsewhere effects that are shown as class resources in this frame */
    public static void render(GuiGraphics g, Layout l, HudScale scale, HudState s, Set<Holder<MobEffect>> elsewhere) {
        Object current = Minecraft.getInstance().getConnection();
        if (current != connection) {
            connection = current;
            LEFT.clear();
            RIGHT.clear();
        }
        int capacity = rows(scale) * Layout.EFFECTS_PER_ROW;
        long now = Util.getMillis();
        List<Icon> icons = new ArrayList<>();
        List<Text> texts = new ArrayList<>();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        side(g, l, l.cx() + Layout.EFFECTS_LEFT_X, LEFT, effects(s, true, elsewhere), capacity, now, icons, texts);
        side(g, l, l.cx() + Layout.EFFECTS_RIGHT_X, RIGHT, effects(s, false, elsewhere), capacity, now, icons, texts);
        draw(g, icons);
        RenderSystem.disableBlend();
        if (!texts.isEmpty()) {
            g.drawManaged(() -> texts.forEach(t -> PixelFont.draw(g, t.text, t.x, t.y, t.color)));
        }
    }

    static int rows(HudScale scale) {
        return scale.gui() >= LARGE_SCALE ? Math.min(ROWS_AT_LARGE_SCALE, HudscopeConfig.maxEffectRows()) : HudscopeConfig.maxEffectRows();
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

    private static void side(GuiGraphics g, Layout l, int left, EffectPlaces places, List<HudState.Effect> effects, int capacity, long now,
                             List<Icon> icons, List<Text> texts) {
        places.update(effects, capacity, now);
        boolean besideWide = false;
        for (int i = 0; i < places.places().size(); i++) {
            EffectPlaces.Entry entry = places.places().get(i);
            besideWide = entry.active() && effect(g, entry, i, left, l.effectY(i / Layout.EFFECTS_PER_ROW), now,
                    besideWide && i % Layout.EFFECTS_PER_ROW > 0, icons, texts);
        }
        if (places.waiting() > 0) {
            String more = "+" + places.waiting();
            int size = Layout.EFFECT_ICON;
            texts.add(new Text(more, left + (Layout.EFFECTS_PER_ROW - 1) * Layout.EFFECT_PITCH + (size - PixelFont.width(more)) / 2,
                    l.effectY((capacity - 1) / Layout.EFFECTS_PER_ROW) + (size - PixelFont.HEIGHT) / 2, BeltStyle.SMALL_TEXT));
        }
    }

    /**
     * A time like "12:34" fills the whole width of a place, two white ones side by side read as one number. So the second one is darker.
     *
     * @param besideWide the effect to the left has such a time in white
     * @return this one has such a time in white
     */
    private static boolean effect(GuiGraphics g, EffectPlaces.Entry entry, int place, int left, int y, long now, boolean besideWide,
                                  List<Icon> icons, List<Text> texts) {
        int column = place % Layout.EFFECTS_PER_ROW;
        if (entry.lastPlace != place) {
            // slides within a row; a new effect, or one that changes the row, fades in
            boolean sameRow = entry.lastPlace >= 0 && entry.lastPlace / Layout.EFFECTS_PER_ROW == place / Layout.EFFECTS_PER_ROW;
            entry.slide = sameRow ? (entry.lastPlace - place) * Layout.EFFECT_PITCH : 0;
            entry.movedAt = now;
            entry.lastPlace = place;
        }
        float moved = Math.min(1f, (now - entry.movedAt) / MOVE_MS);
        int x = left + column * Layout.EFFECT_PITCH + Math.round(entry.slide * (1f - moved));
        float fade = entry.slide != 0 ? 1f : moved;

        HudState.Effect effect = entry.effect;
        float alpha = fade * (effect.ambient() ? AMBIENT_ALPHA : blink(effect.ticksLeft()));
        boolean drawnByMod = ClientServices.HUD.drawEffectIcon(effect.instance(), g, x, y, alpha);
        if (!drawnByMod) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getMobEffectTextures().get(effect.effect());
            int size = iconSize(sprite);
            int inset = (Layout.EFFECT_ICON - size) / 2;
            icons.add(new Icon(sprite, x + inset, y + inset, size, alpha));
        }
        int opacity = Math.round(fade * 255f) << 24;
        if (effect.level() > 1 && !drawnByMod) {
            String level = String.valueOf(effect.level());
            texts.add(new Text(level, x + Layout.EFFECT_ICON - 1 - PixelFont.width(level), y + 1, opacity | BeltStyle.EFFECT_LEVEL_TEXT & 0xFFFFFF));
        }
        if (effect.ticksLeft() < 0) {
            return false;
        }
        String time = time(effect.ticksLeft());
        int width = PixelFont.width(time);
        boolean wide = width >= Layout.EFFECT_PITCH - 1;
        boolean darker = wide && besideWide;
        texts.add(new Text(time, x + (Layout.EFFECT_ICON - width) / 2, y + Layout.EFFECT_TIME_Y,
                opacity | (darker ? BeltStyle.EFFECT_TIME_DARK_TEXT : BeltStyle.SMALL_TEXT) & 0xFFFFFF));
        return wide && !darker;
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

    /** All icons are in the same atlas, so they go out in one draw call. */
    private static void draw(GuiGraphics g, List<Icon> icons) {
        if (icons.isEmpty()) {
            return;
        }
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderTexture(0, icons.getFirst().sprite.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (Icon icon : icons) {
            TextureAtlasSprite sprite = icon.sprite;
            int size = icon.size;
            float a = Mth.clamp(icon.alpha, 0f, 1f);
            bb.addVertex(m, icon.x, icon.y, 0f).setUv(sprite.getU0(), sprite.getV0()).setColor(1f, 1f, 1f, a);
            bb.addVertex(m, icon.x, icon.y + size, 0f).setUv(sprite.getU0(), sprite.getV1()).setColor(1f, 1f, 1f, a);
            bb.addVertex(m, icon.x + size, icon.y + size, 0f).setUv(sprite.getU1(), sprite.getV1()).setColor(1f, 1f, 1f, a);
            bb.addVertex(m, icon.x + size, icon.y, 0f).setUv(sprite.getU1(), sprite.getV0()).setColor(1f, 1f, 1f, a);
        }
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }
}
