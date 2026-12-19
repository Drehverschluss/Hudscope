package com.drehverschluss.hudscope.hud.orb;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.OrbEffects;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.hud.ThemeDraw;
import com.drehverschluss.hudscope.layout.HudLayers;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.state.HudState;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.Theme;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Draws the orbs with their grooves, the orb frames and the numbers (phase 3). Order: liquid and groove (core shader
 * {@code hudscope:orb}, one quad per orb; fallback {@link OrbPixels}) → frame graphic {@code hudscope:hud/orb_frame}
 * (the right one mirrored) → numbers. {@link #update} computes what both orbs show, once per frame; {@link #draw} draws one of them or both in
 * one pass, {@link #numbers} their numbers. Animations run on the real time of the renderer ({@link Gauge}, {@link Liquid}).
 * <p>
 * What the orbs show (concept §3, §4, §7):
 * <ul>
 *     <li>left orb: health with absorption on top (gold), colour by heart kind, pulse below {@code orbs.lowHealthPulse};
 *     left groove: health of the mount while riding, else hunger with saturation when a mana mod fills the right orb,
 *     else empty;</li>
 *     <li>right orb: mana (red while in debt, blinks on "not enough mana"), or hunger with a saturation line without a
 *     mana mod; right groove: air while vanilla would show it, else stamina (red while exhausted, pulse when low), else
 *     empty.</li>
 * </ul>
 */
public final class OrbRenderer {
    /** Stages in the belt overlays of a theme (Konzept/Werkzeuge/ThemeOverlays.java). */
    static final int BELT_STAGES = 10;

    /** Liquid and groove quad: 73 x 73 GUI pixels, the orb centre is pixel 36 (groove outer edge r 35.5, under a soft frame 36.5). */
    static final int QUAD_SIZE = 73;
    static final int QUAD_CENTER = 36;
    /** The frame graphic: 81 x 81, centre = pixel 40. */
    static final int FRAME_SIZE = 81;
    static final int FRAME_CENTER = 40;
    /** The glass is every pixel whose middle is closer than 27.5 to the middle of the orb (squared; a soft frame fills more). */
    static final float GLASS_PIXELS = 756.25f;

    /**
     * The groove is filled between the angles of the theme (0 = bottom, 180 = top; "Forge" 55 to 175 degrees). It is drawn one degree
     * further at both ends, under the end caps or the decorations, and a full groove reaches that far, so the last pixel row under the cap
     * is filled too.
     */
    static final float GROOVE_OVERHANG = 1f;

    /** One calm pulse in this many seconds (low health, low stamina). */
    static final long PULSE_MS = 1600;
    static final float PULSE_SECONDS = PULSE_MS / 1000f;
    /** Pulse fades in and out within this time instead of switching. */
    static final float PULSE_FADE_SECONDS = 0.3f;
    /** The stamina groove pulses at or below this share (and while not exhausted). */
    static final float STAMINA_LOW = 0.25f;
    /** "Not enough mana": this many blinks of this length. */
    static final int BLINKS = 3;
    static final long BLINK_MS = 300;

    // ---- body temperature (Cold Sweat), in its degrees: ±100 hurts; its icon changes at ±33.3 and ±66.7, its effects run from ±50 to ±100
    /** Rime grows from here to {@link #CRYSTALS_FROM}. */
    static final float RIME_FROM = -33f;
    static final float CRYSTALS_FROM = -50f;
    /** The whole glass frosts over from here to {@link #HURT}, where the cold starts to hurt. */
    static final float FROST_FROM = -95f;
    static final float HURT = 100f;
    /**
     * Simmering and the glowing rim from here to {@link #BOIL_FROM}; boiling, steam, soot and embers from there to {@link #HURT} (the
     * soot follows the strength of Cold Sweat's heat haze, which has this range by default). The whole glass is sooted from
     * {@link #SCORCH_FROM} to {@link #HURT}.
     */
    static final float SIMMER_FROM = 33f;
    static final float BOIL_FROM = 50f;
    static final float SCORCH_FROM = 95f;
    /** The glowing rim and the cracks glow up and down once in this time; the embers flicker and the steam in the glass rises a row per step. */
    static final long GLOW_MS = 2000;
    static final long FLICKER_MS = 120;
    /** The glowing edges of the frames fade in over this many degrees from {@link #BOIL_FROM}; at the darkest of the pulse this share stays. */
    static final float FRAME_GLOW_FADE = 10f;
    static final float FRAME_GLOW_LOW = 0.45f;
    /**
     * The glowing edge breaks open into lava cracks, and lava lines run over the belt, from this strength of the soot on (+75 by default)
     * up to the full one; icicles hang on the belt from this strength of the crystals on. Lava at the darkest of the pulse keeps this share.
     */
    static final float LAVA_FROM_SOOT = 0.5f;
    static final float BELT_ICICLES_FROM_CRYSTALS = 0.25f;
    static final float LAVA_LOW = 0.65f;
    /** The lava is multiplied with this at the damage threshold (from yellow-orange to red). */
    static final int LAVA_HURT_TINT = 0xFFFF7060;
    /** Share of the heat for the bubbles at the end of the simmering. */
    static final float SIMMER_HEAT = 0.35f;
    /** Flash when the temperature hurts. */
    static final long FLASH_MS = 350;
    /** The ice lid follows a change of the frozen health at this many rows per second. */
    static final float DECK_ROWS_PER_SECOND = 24f;
    /** Steam above the frame: at most this many wisps per orb, each rises this many pixels in this many seconds. */
    static final int STEAM_WISPS = 10;
    static final int STEAM_RISE = 22;
    static final float STEAM_SECONDS = 2f;

    private static final long START = Util.getMillis();

    private static final Gauge LIFE = new Gauge();
    private static final Gauge LIFE_TOTAL = new Gauge();
    private static final Gauge LEFT_GROOVE = new Gauge();
    private static final Gauge LEFT_GROOVE_LINE = new Gauge();
    private static final Gauge RIGHT = new Gauge();
    private static final Gauge RIGHT_LINE = new Gauge();
    private static final Gauge RIGHT_GROOVE = new Gauge();

    private static final Liquid LEFT_LIQUID = new Liquid(11, 1.0);
    private static final Liquid RIGHT_LIQUID = new Liquid(4242, 0.89);
    private static final PlayerMotion MOTION = new PlayerMotion();

    private static float lifePulseAmount;
    private static float deckShown = -1f;
    private static float leftBoil;
    private static float rightBoil;
    private static FrameFx leftFrame = FrameFx.NONE;
    private static FrameFx rightFrame = FrameFx.NONE;
    private static float staminaPulseAmount;
    private static long lastFrame;
    private static float previewTime;
    private static float previewNow;
    /** What the orbs show in this frame ({@link #update}). */
    private static OrbView leftShown;
    private static OrbView rightShown;
    private static double seconds;
    private static boolean warned;
    private static boolean shaderFailed;

    private OrbRenderer() {}

    /** Every frame the orbs are shown, before anything of the HUD is drawn: levels, liquids, the effects on glass, frames and belt ends. */
    public static void update(HudState s) {
        long now = Util.getMillis();
        float dt = lastFrame == 0 ? 0f : Mth.clamp((now - lastFrame) / 1000f, 0f, 0.25f);
        lastFrame = now;
        seconds = (now - START) / 1000.0;
        float time = ((now - START) % PULSE_MS) / 1000f;
        MOTION.update(dt);
        boolean trail = HudscopeConfig.damageTrail();

        previewNow = previewStrength(s.preview(), dt);
        leftShown = leftView(s, now, dt, time, seconds, trail);
        rightShown = rightView(s, now, dt, time, seconds, trail);
    }

    /**
     * A rectangle on the belt lies completely in the glass of an orb that is drawn in front of the belt. Every pixel of the glass is opaque (liquid,
     * empty glass, ice, soot; shader and fallback alike), so nothing of the rectangle can be seen. Not for the ring and the groove, which may have
     * gaps.
     */
    public static boolean hides(Layout l, int x, int y, int width, int height) {
        return !l.creative() && (inGlass(x - l.leftOrbX(), y - l.leftOrbY(), width, height) && HudLayers.inFront(HudPart.LEFT_ORB, HudPart.BELT)
                || inGlass(x - l.rightOrbX(), y - l.rightOrbY(), width, height) && HudLayers.inFront(HudPart.RIGHT_ORB, HudPart.BELT));
    }

    /** All pixels from {@code dx, dy} (from the middle pixel of the orb) on belong to the glass: then those in its corners do. */
    private static boolean inGlass(int dx, int dy, int width, int height) {
        int x = Math.max(Math.abs(dx), Math.abs(dx + width - 1));
        int y = Math.max(Math.abs(dy), Math.abs(dy + height - 1));
        return x * x + y * y < GLASS_PIXELS;
    }

    /** Draws the left orb, the right one or both in one pass, without the numbers ({@link #update} first). */
    public static void draw(GuiGraphics g, Layout l, boolean left, boolean right) {
        fills(g, l, left ? leftShown : null, right ? rightShown : null);
        frames(g, l, left, right);
        float boilLeft = left ? leftBoil : 0f;
        float boilRight = right ? rightBoil : 0f;
        if (boilLeft > 0f || boilRight > 0f) {
            g.drawManaged(() -> {
                steam(g, l.leftOrbX(), l.leftOrbY(), boilLeft, seconds, 0);
                steam(g, l.rightOrbX(), l.rightOrbY(), boilRight, seconds, 1);
            });
        }
    }

    // ------------------------------------------------------------------------------------------------ what to show

    private static OrbView leftView(HudState s, long now, float dt, float time, double seconds, boolean trail) {
        float health = Math.max(0f, s.health());
        float absorption = Math.max(0f, s.absorption());
        // with absorption the orb holds health + absorption: the red part shrinks, the gold layer sits on top
        float scale = Math.max(1f, Math.max(s.maxHealth(), health + absorption));
        LIFE.update(health / scale, now, false, "life");
        LIFE_TOTAL.update((health + absorption) / scale, now, trail, "life");
        float life = Math.min(LIFE.shown(), LIFE_TOTAL.shown());
        float liquidRows = rows(life);
        float goldRows = Math.max(liquidRows, rows(LIFE_TOTAL.shown()));
        float trailRows = Math.max(goldRows, rows(LIFE_TOTAL.trail()));

        double threshold = HudscopeConfig.lowHealthPulse();
        boolean low = threshold > 0 && health > 0 && health / Math.max(1f, s.maxHealth()) <= threshold;
        lifePulseAmount = fade(lifePulseAmount, low, dt);

        float grooveEnd = 0f;
        float grooveLineEnd = 0f;
        int grooveColor = OrbStyle.GROOVE_HUNGER;
        if (s.vehicle().healthShown()) {
            LEFT_GROOVE.update(s.vehicle().health() / Math.max(1f, s.vehicle().maxHealth()), now, false, "mount");
            LEFT_GROOVE_LINE.update(0f, now, false, "mount");
            grooveEnd = grooveAngle(LEFT_GROOVE.shown());
            grooveColor = OrbStyle.GROOVE_MOUNT;
        } else if (s.mana().present()) {
            LEFT_GROOVE.update(s.food() / 20f, now, false, "hunger");
            LEFT_GROOVE_LINE.update(s.saturation() / 20f, now, false, "hunger");
            grooveEnd = grooveAngle(LEFT_GROOVE.shown());
            grooveLineEnd = grooveAngle(LEFT_GROOVE_LINE.shown());
            grooveColor = s.hungerEffect() ? OrbStyle.GROOVE_HUNGER_EFFECT : OrbStyle.GROOVE_HUNGER;
        } else {
            LEFT_GROOVE.update(0f, now, false, "none");
            LEFT_GROOVE_LINE.update(0f, now, false, "none");
        }
        OrbView.Preview preview = leftPreview(s, scale, !s.vehicle().healthShown() && s.mana().present());
        HudState.Temperature t = HudscopeConfig.temperatureOrbEffects().health() ? s.temperature() : HudState.Temperature.ABSENT;
        OrbView.Cold cold = cold(t, s, scale, now, dt);
        leftBoil = boil(t);
        liquid(LEFT_LIQUID, seconds, dt, LIFE_TOTAL.change(), new Liquid.Levels(liquidRows, goldRows, trailRows, 0f, preview.liquidRows(), 0f,
                cold.deck(), still(t), bubbleHeat(t)));
        leftFrame = frameFx(t, now);
        return new OrbView(LEFT_LIQUID.columns, LEFT_LIQUID.bubbles(), LEFT_LIQUID.spot, pulse(lifePulseAmount, time), 0f, -1,
                grooveEnd, grooveLineEnd, 0f, preview,
                lifeStyle(s.heart()), OrbStyle.SATURATION, grooveColor, OrbStyle.GROOVE_SATURATION, cold, heat(t, now));
    }

    private static OrbView rightView(HudState s, long now, float dt, float time, double seconds, boolean trail) {
        HudState.Mana mana = s.mana();
        OrbStyle style;
        float lineRows = 0f;
        float flash = 0f;
        if (mana.present() && mana.current() < 0f) {
            float limit = mana.debtLimit() > 0f ? mana.debtLimit() : Math.max(1f, mana.max());
            RIGHT.update(-mana.current() / limit, now, trail, "debt");
            RIGHT_LINE.update(0f, now, false, "debt");
            style = OrbStyle.MANA_DEBT;
        } else if (mana.present()) {
            RIGHT.update(mana.current() / Math.max(1f, mana.max()), now, trail, "mana");
            RIGHT_LINE.update(0f, now, false, "mana");
            style = OrbStyle.MANA;
        } else {
            RIGHT.update(s.food() / 20f, now, trail, "hunger");
            RIGHT_LINE.update(s.saturation() / 20f, now, false, "hunger");
            lineRows = rows(RIGHT_LINE.shown());
            style = s.hungerEffect() ? OrbStyle.HUNGER_EFFECT : OrbStyle.HUNGER;
        }
        if (mana.present()) {
            flash = blink(now, mana.insufficientAt());
        }
        float liquidRows = rows(RIGHT.shown());
        float trailRows = Math.max(liquidRows, rows(RIGHT.trail()));

        float grooveEnd = 0f;
        int grooveColor = OrbStyle.GROOVE_AIR;
        boolean lowStamina = false;
        if (s.airShown()) {
            RIGHT_GROOVE.update(s.air() / Math.max(1f, s.maxAir()), now, false, "air");
            grooveEnd = grooveAngle(RIGHT_GROOVE.shown());
        } else if (s.stamina().present()) {
            HudState.Stamina stamina = s.stamina();
            float level = stamina.current() / Math.max(1f, stamina.max());
            RIGHT_GROOVE.update(level, now, false, stamina.kind());
            grooveEnd = grooveAngle(RIGHT_GROOVE.shown());
            grooveColor = stamina.depleted() ? OrbStyle.GROOVE_STAMINA_DEPLETED : OrbStyle.GROOVE_STAMINA;
            lowStamina = !stamina.depleted() && level <= STAMINA_LOW;
        } else {
            RIGHT_GROOVE.update(0f, now, false, "none");
        }
        staminaPulseAmount = fade(staminaPulseAmount, lowStamina, dt);
        OrbView.Preview preview = mana.present() ? OrbView.Preview.NONE : hungerPreview(s);
        // the same glass as the health orb, but no ice lid (no game rule for mana or hunger) and no flash (the damage hits the health)
        HudState.Temperature t = HudscopeConfig.temperatureOrbEffects().right() ? s.temperature() : HudState.Temperature.ABSENT;
        rightBoil = boil(t);
        rightFrame = frameFx(t, now);
        liquid(RIGHT_LIQUID, seconds, dt, RIGHT.change(),
                new Liquid.Levels(liquidRows, liquidRows, trailRows, lineRows, preview.liquidRows(), preview.lineRow(), -1, still(t), bubbleHeat(t)));
        return new OrbView(RIGHT_LIQUID.columns, RIGHT_LIQUID.bubbles(), RIGHT_LIQUID.spot, 0f, flash, 1,
                grooveEnd, 0f, pulse(staminaPulseAmount, time), preview,
                style, OrbStyle.SATURATION, grooveColor, OrbStyle.GROOVE_SATURATION, glass(t), heat(t, now));
    }

    // ------------------------------------------------------------------------------------------------ body temperature

    /** 0 at {@code from}, 1 at {@code to} (either direction), linear in between. */
    static float ramp(float value, float from, float to) {
        return Mth.clamp((value - from) / (to - from), 0f, 1f);
    }

    /** Heat for the bubbles: simmering up to {@link #SIMMER_HEAT}, then boiling up to 1. Nothing below {@link #SIMMER_FROM}. */
    static float heat(float body) {
        return body < BOIL_FROM ? SIMMER_HEAT * ramp(body, SIMMER_FROM, BOIL_FROM) : SIMMER_HEAT + (1f - SIMMER_HEAT) * ramp(body, BOIL_FROM, HURT);
    }

    private static float bubbleHeat(HudState.Temperature t) {
        return t.present() ? heat(t.body()) : 0f;
    }

    /** Boiling with steam, 0-1. */
    private static float boil(HudState.Temperature t) {
        return t.present() ? ramp(t.body(), BOIL_FROM, HURT) : 0f;
    }

    /** The cold makes the liquid sluggish from {@link #CRYSTALS_FROM} on; at the damage threshold it stands completely still. */
    static float still(HudState.Temperature t) {
        return t.present() ? ramp(t.body(), CRYSTALS_FROM, -HURT) : 0f;
    }

    /**
     * Opacity of the frame overlays: the frost follows the crystals, the icicles the frosted glass, the soot the soot in the glass (full
     * from the damage threshold on); the glow fades in from {@link #BOIL_FROM}, pulses, and turns from orange to red towards
     * {@link #HURT}.
     */
    record FrameFx(float frost, float icicles, float soot, float glow, int glowColor, float lava, float lavaAlpha, int lavaTint, float beltIcicles) {
        static final FrameFx NONE = new FrameFx(0f, 0f, 0f, 0f, OrbStyle.FRAME_GLOW, 0f, 0f, 0xFFFFFFFF, 0f);

        boolean any() {
            return frost > 0f || icicles > 0f || soot > 0f || glow > 0f || lava > 0f || beltIcicles > 0f;
        }
    }

    static FrameFx frameFx(HudState.Temperature t, long now) {
        if (!t.present()) {
            return FrameFx.NONE;
        }
        float body = t.body();
        float soot = body >= HURT ? 1f : t.scorch() >= 0f ? t.scorch() : ramp(body, BOIL_FROM, HURT);
        float glow = ramp(body, BOIL_FROM, BOIL_FROM + FRAME_GLOW_FADE);
        if (glow > 0f) {
            float pulse = 0.5f - 0.5f * Mth.cos((now % GLOW_MS) * Mth.TWO_PI / GLOW_MS);
            glow *= FRAME_GLOW_LOW + (1f - FRAME_GLOW_LOW) * pulse;
        }
        float hurt = ramp(body, SCORCH_FROM, HURT);
        int color = mixColor(OrbStyle.FRAME_GLOW, OrbStyle.FRAME_GLOW_HURT, hurt);
        float lava = ramp(soot, LAVA_FROM_SOOT, 1f);
        float pulse = 0.5f - 0.5f * Mth.cos((now % GLOW_MS) * Mth.TWO_PI / GLOW_MS);
        float lavaAlpha = lava > 0f ? Math.min(1f, lava * 3f) * (LAVA_LOW + (1f - LAVA_LOW) * pulse) : 0f;
        return new FrameFx(t.freeze(), ramp(body, FROST_FROM, -HURT), soot, glow, color, lava, lavaAlpha, mixColor(0xFFFFFFFF, LAVA_HURT_TINT, hurt),
                ramp(t.freeze(), BELT_ICICLES_FROM_CRYSTALS, 1f));
    }

    private static int mixColor(int a, int b, float k) {
        int r = Math.round((a >> 16 & 255) + ((b >> 16 & 255) - (a >> 16 & 255)) * k);
        int g = Math.round((a >> 8 & 255) + ((b >> 8 & 255) - (a >> 8 & 255)) * k);
        int bl = Math.round((a & 255) + ((b & 255) - (a & 255)) * k);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** Ice in the glass of the right orb: rime, crystals and frost like the health orb; no lid, no flash. */
    private static OrbView.Cold glass(HudState.Temperature t) {
        if (!t.present()) {
            return OrbView.Cold.NONE;
        }
        return new OrbView.Cold(ramp(t.body(), RIME_FROM, CRYSTALS_FROM), t.freeze(), ramp(t.body(), FROST_FROM, -HURT), -1, 0f, OrbStyle.FLASH_COLD);
    }

    /**
     * Heat in the glass: the glowing rim follows the body temperature from {@link #SIMMER_FROM}, soot and embers the strength of Cold
     * Sweat's heat haze (or a fixed range without it), the sooted glass and the steam the temperature again.
     */
    static OrbView.Heat heat(HudState.Temperature t, long now) {
        if (!t.present()) {
            return OrbView.Heat.NONE;
        }
        float rim = ramp(t.body(), SIMMER_FROM, BOIL_FROM);
        float soot = t.scorch() >= 0f ? t.scorch() : ramp(t.body(), BOIL_FROM, HURT);
        float scorched = ramp(t.body(), SCORCH_FROM, HURT);
        float steam = ramp(t.body(), BOIL_FROM, HURT);
        if (rim <= 0f && soot <= 0f && steam <= 0f) {
            return OrbView.Heat.NONE;
        }
        float glow = 0.5f - 0.5f * Mth.cos((now % GLOW_MS) * Mth.TWO_PI / GLOW_MS);
        return new OrbView.Heat(rim, soot, scorched, glow, steam, (int) (now / FLICKER_MS % 4096));
    }

    /**
     * Ice of the health orb. Rime and frost follow the body temperature; the crystals follow the strength of Cold Sweat's frozen
     * hearts (they start and are full where its cold effects are, also with changed data packs). The ice lid starts at the health up
     * to which the player still heals: everything above it, absorption included, does not come back by healing.
     */
    private static OrbView.Cold cold(HudState.Temperature t, HudState s, float scale, long now, float dt) {
        if (!t.present()) {
            deckShown = -1f;
            return OrbView.Cold.NONE;
        }
        float rime = ramp(t.body(), RIME_FROM, CRYSTALS_FROM);
        float frost = ramp(t.body(), FROST_FROM, -HURT);
        int deck = -1;
        if (t.showFrozen() && t.frozen() > 0) {
            float target = Mth.clamp((s.maxHealth() - t.frozen()) / scale * Liquid.ROWS, 0f, Liquid.ROWS - 1f);
            float step = DECK_ROWS_PER_SECOND * dt;
            deckShown = deckShown < 0f ? target : deckShown + Mth.clamp(target - deckShown, -step, step);
            deck = Math.round(deckShown);
        } else {
            deckShown = -1f;
        }
        long sinceCold = now - t.coldHitAt();
        long sinceHeat = now - t.heatHitAt();
        float flash = 0f;
        int flashColor = OrbStyle.FLASH_COLD;
        if (t.coldHitAt() > 0 && sinceCold >= 0 && sinceCold < FLASH_MS) {
            flash = 1f - (float) sinceCold / FLASH_MS;
        }
        if (t.heatHitAt() > 0 && sinceHeat >= 0 && sinceHeat < FLASH_MS && 1f - (float) sinceHeat / FLASH_MS > flash) {
            flash = 1f - (float) sinceHeat / FLASH_MS;
            flashColor = OrbStyle.FLASH_HEAT;
        }
        return new OrbView.Cold(rime, t.freeze(), frost, deck, flash, flashColor);
    }

    /**
     * Wisps of steam rising above the frame of an orb while it boils (whole pixels, the same for shader and fallback). They grow as
     * they rise and fade out; {@code seed} gives the right orb its own ones.
     */
    private static void steam(GuiGraphics g, int x0, int orbY, float boil, double seconds, int seed) {
        if (boil <= 0f) {
            return;
        }
        int wisps = Mth.ceil(boil * STEAM_WISPS);
        int y0 = orbY - FRAME_CENTER - 1;
        for (int i = 0; i < wisps; i++) {
            double t = seconds / STEAM_SECONDS + i * 0.29 + seed * 0.13;
            int cycle = (int) Math.floor(t);
            float p = (float) (t - cycle);
            int x = x0 + Math.round(-15f + 30f * Noise.random(173 + i + 31 * seed, cycle) + 2f * Mth.sin(p * 5f + i));
            int y = y0 + 3 - Math.round(p * STEAM_RISE);
            int alpha = Math.round(235f * boil * (1f - p) * Math.min(1f, p * 5f));
            if (alpha <= 0) {
                continue;
            }
            int color = alpha << 24 | (OrbStyle.STEAM & 0xFFFFFF);
            int w = 2 + i % 3 + Math.round(2f * p);
            int h = 1 + (i % 2) + Math.round(p);
            g.fill(x - w / 2, y, x - w / 2 + w, y + h, color);
            if (w >= 4) { // a softer edge on the bigger ones
                g.fill(x - w / 2 + 1, y - 1, x - w / 2 + w - 1, y, alpha / 2 << 24 | (OrbStyle.STEAM & 0xFFFFFF));
            }
        }
    }

    private static void liquid(Liquid liquid, double seconds, float dt, float change, Liquid.Levels levels) {
        if (HudscopeConfig.slosh()) {
            liquid.slosh.update(dt, change, MOTION.lean(), MOTION.push());
        } else {
            liquid.slosh.reset();
        }
        liquid.update(seconds, dt, levels);
    }

    // ------------------------------------------------------------------------------------------------ preview of the held food

    /** How strong the preview is in this frame: starts at 0 when food is taken in the hand and stays a moment at both ends. */
    private static float previewStrength(HudState.FoodPreview preview, float dt) {
        if (preview.strength() <= 0f) {
            previewTime = 0f;
            return 0f;
        }
        previewTime = (previewTime + dt) % PULSE_SECONDS;
        return preview.strength() * Mth.clamp(0.5f - Mth.cos(previewTime * Mth.TWO_PI / PULSE_SECONDS), 0f, 1f);
    }

    /** The preview on the health orb and the hunger groove. */
    private static OrbView.Preview leftPreview(HudState s, float scale, boolean hunger) {
        HudState.FoodPreview p = s.preview();
        if (previewNow <= 0f) {
            return OrbView.Preview.NONE;
        }
        boolean heals = p.health() > s.health();
        return new OrbView.Preview(heals ? rows((p.health() + Math.max(0f, s.absorption())) / scale) : 0f, 0f,
                hunger && p.food() > s.food() ? grooveAngle(p.food() / 20f) : 0f,
                hunger && p.saturation() > s.saturation() ? grooveAngle(p.saturation() / 20f) : 0f, previewNow);
    }

    /** The preview on the hunger orb (no mana mod). */
    private static OrbView.Preview hungerPreview(HudState s) {
        HudState.FoodPreview p = s.preview();
        if (previewNow <= 0f) {
            return OrbView.Preview.NONE;
        }
        return new OrbView.Preview(p.food() > s.food() ? rows(p.food() / 20f) : 0f, p.saturation() > s.saturation() ? rows(p.saturation() / 20f) : 0f,
                0f, 0f, previewNow);
    }

    static OrbStyle lifeStyle(HudState.HeartKind heart) {
        return switch (heart) {
            case FATALLY_POISONED -> OrbStyle.FATAL_POISON;
            case POISONED -> OrbStyle.POISON;
            case WITHERED -> OrbStyle.WITHER;
            case FROZEN -> OrbStyle.FROST;
            case NORMAL -> OrbStyle.LIFE;
        };
    }

    /** Level 0-1 as rows of the liquid (0-55, not rounded); any level above 0 shows at least one row, only a full one all. */
    static float rows(float level) {
        if (!(level > 0f)) {
            return 0f;
        }
        return level >= 0.995f ? Liquid.ROWS : Mth.clamp(level * Liquid.ROWS, 1f, Liquid.ROWS - 1f);
    }

    /** Level 0-1 as end angle of a groove fill (0 = empty). */
    static float grooveAngle(float level) {
        if (!(level > 0f)) {
            return 0f;
        }
        Theme theme = ThemeManager.active();
        return level >= 0.999f ? theme.grooveTo() + GROOVE_OVERHANG : theme.grooveFrom() + level * (theme.grooveTo() - theme.grooveFrom());
    }

    private static float fade(float amount, boolean on, float dt) {
        float step = dt / PULSE_FADE_SECONDS;
        return on ? Math.min(1f, amount + step) : Math.max(0f, amount - step);
    }

    private static float pulse(float amount, float time) {
        if (amount <= 0f) {
            return 0f;
        }
        return amount * (0.5f - 0.5f * Mth.cos(time * Mth.TWO_PI / PULSE_SECONDS));
    }

    /** Blink after "not enough mana" at {@code at} ({@code Util.getMillis()}, 0 = never): {@link #BLINKS} soft flashes. */
    static float blink(long now, long at) {
        long elapsed = now - at;
        if (at <= 0 || elapsed < 0 || elapsed >= BLINKS * BLINK_MS) {
            return 0f;
        }
        return Mth.sin((float) Math.PI * (elapsed % BLINK_MS) / BLINK_MS);
    }

    // ------------------------------------------------------------------------------------------------ drawing

    /** Liquid and groove; null: that orb is not drawn now. */
    private static void fills(GuiGraphics g, Layout l, OrbView left, OrbView right) {
        int leftX = l.leftOrbX() - QUAD_CENTER;
        int leftY = l.leftOrbY() - QUAD_CENTER;
        int rightX = l.rightOrbX() - QUAD_CENTER;
        int rightY = l.rightOrbY() - QUAD_CENTER;
        Theme theme = ThemeManager.active();
        Graphic leftFrame = theme.part(ThemePart.ORB_FRAME);
        Graphic rightFrame = theme.rightFrame() != null ? theme.rightFrame() : leftFrame;
        int leftSoft = soft(leftFrame);
        int rightSoft = soft(rightFrame);
        ShaderInstance shader = shaderFailed ? null : ClientServices.HUD.orbShader();
        if (shader != null) {
            warned = false;
            try {
                g.flush();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShader(() -> shader);
                if (left != null) {
                    quad(g, shader, leftX, leftY, left, leftSoft);
                }
                if (right != null) {
                    quad(g, shader, rightX, rightY, right, rightSoft);
                }
                return;
            } catch (RuntimeException e) {
                shaderFailed = true;
                Constants.LOG.warn("Hudscope: drawing the orbs with the core shader hudscope:orb failed, drawing them with GuiGraphics "
                        + "from now on (same look, a bit slower)", e);
                warned = true;
            }
        } else if (!warned) {
            warned = true;
            Constants.LOG.warn("Hudscope: the orb core shader hudscope:orb is not available ({}), drawing the orbs with GuiGraphics "
                    + "instead (same look, a bit slower)", problem());
        }
        g.drawManaged(() -> {
            if (left != null) {
                OrbPixels.draw(g, leftX, leftY, left, leftSoft);
            }
            if (right != null) {
                OrbPixels.draw(g, rightX, rightY, right, rightSoft);
            }
        });
    }

    /**
     * Liquid and groove reach under the frame where it hides them (checked when the theme is loaded, {@link Graphic#soft}); only frames
     * of a higher resolution, so the frame cuts the visible edge at its own resolution. Frames of scale 1 draw as in 0.4.0.
     */
    private static int soft(Graphic frame) {
        return frame == null || frame.scale() <= 1 ? 0 : frame.soft();
    }

    private static String problem() {
        if (shaderFailed) {
            return "drawing with it failed before";
        }
        String problem = ClientServices.HUD.orbShaderProblem();
        return problem != null ? problem : "no shader registered";
    }

    private static void quad(GuiGraphics g, ShaderInstance shader, int x, int y, OrbView v, int soft) {
        shader.safeGetUniform("Columns").set(v.columns());
        shader.safeGetUniform("Bubbles").set(v.bubbles());
        shader.safeGetUniform("Spot").set(v.spot());
        OrbView.Preview p = v.preview();
        shader.safeGetUniform("Fx").set(v.pulse(), v.flash(), (float) v.side(), p.strength());
        shader.safeGetUniform("Groove").set(v.grooveEnd(), v.grooveLineEnd(), v.groovePulse(), 0f);
        shader.safeGetUniform("Preview").set(p.grooveEnd(), p.grooveLineEnd());
        color(shader, "ColorTop", v.style().top());
        color(shader, "ColorBottom", v.style().bottom());
        color(shader, "ColorSurface", v.style().surface());
        color(shader, "ColorTrail", v.style().trail());
        color(shader, "ColorGold", OrbStyle.GOLD);
        color(shader, "ColorLine", v.lineColor());
        color(shader, "ColorGlass", v.style().glass());
        color(shader, "GrooveFill", v.grooveFill());
        color(shader, "GrooveLine", v.grooveLine());
        Theme theme = ThemeManager.active();
        color(shader, "GrooveEmpty", theme.colors().grooveEmpty());
        shader.safeGetUniform("GrooveRange").set(theme.grooveFrom() - GROOVE_OVERHANG, theme.grooveTo() + GROOVE_OVERHANG);
        shader.safeGetUniform("Soft").set((soft & Graphic.SOFT_GLASS) != 0 ? 1f : 0f, (soft & Graphic.SOFT_GROOVE) != 0 ? 1f : 0f);
        OrbView.Cold cold = v.cold();
        shader.safeGetUniform("Cold").set(cold.rime(), cold.crystals(), cold.frost(), (float) cold.deck());
        int f = cold.flashColor();
        shader.safeGetUniform("Flash").set((f >> 16 & 255) / 255f, (f >> 8 & 255) / 255f, (f & 255) / 255f, cold.flash());
        color(shader, "ColorFrost", OrbStyle.RIME);
        color(shader, "ColorIce", OrbStyle.ICE);
        OrbView.Heat heat = v.heat();
        shader.safeGetUniform("Heat").set(heat.rim(), heat.soot(), heat.scorched(), heat.pulse());
        shader.safeGetUniform("Boil").set((float) Math.round(heat.steam() * OrbPixels.STEAM_DENSITY), (float) heat.step());
        color(shader, "ColorSoot", OrbStyle.SOOT);
        color(shader, "ColorEmber", OrbStyle.EMBER);
        color(shader, "ColorEmberHot", OrbStyle.EMBER_HOT);
        color(shader, "ColorSteam", OrbStyle.STEAM);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(m, x, y, 0f).setUv(0f, 0f);
        bb.addVertex(m, x, y + QUAD_SIZE, 0f).setUv(0f, QUAD_SIZE);
        bb.addVertex(m, x + QUAD_SIZE, y + QUAD_SIZE, 0f).setUv(QUAD_SIZE, QUAD_SIZE);
        bb.addVertex(m, x + QUAD_SIZE, y, 0f).setUv(QUAD_SIZE, 0f);
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    private static void color(ShaderInstance shader, String name, int argb) {
        shader.safeGetUniform(name).set((argb >> 16 & 255) / 255f, (argb >> 8 & 255) / 255f, (argb & 255) / 255f, 1f);
    }

    /**
     * The frame graphic of the theme over the orbs with what moves on it; the right one is the left one mirrored (u swapped), or a file of its
     * own. Then the temperature overlays on each frame (under the numbers and the steam): soot, glow, lava, frost, icicles. Without decorations only the
     * 81 x 81 box of each frame is drawn.
     */
    private static void frames(GuiGraphics g, Layout l, boolean drawLeft, boolean drawRight) {
        Theme theme = ThemeManager.active();
        Graphic frame = theme.part(ThemePart.ORB_FRAME);
        if (frame == null) {
            return;
        }
        int leftY = l.leftOrbY() - FRAME_CENTER;
        int rightY = l.rightOrbY() - FRAME_CENTER;
        int left = l.leftOrbX() - FRAME_CENTER;
        int right = l.rightOrbX() - FRAME_CENTER;
        ThemeDraw.Clip clip = Layout.orbClip();
        boolean mirror = theme.rightFrame() == null;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        if (drawLeft) {
            ThemeDraw.canvas(g, frame, left, leftY, clip, 0, frame.height());
            ThemeDraw.animations(g, theme.animations(ThemePart.ORB_FRAME, false), left, leftY, FRAME_SIZE, clip, false, p -> false);
        }
        if (drawRight) {
            ThemeDraw.quad(g, mirror ? frame : theme.rightFrame(), right, rightY, FRAME_SIZE, clip, mirror);
            ThemeDraw.animations(g, theme.animations(ThemePart.ORB_FRAME, true), right, rightY, FRAME_SIZE, clip, mirror, p -> false);
        }
        if (drawLeft) {
            overlays(g, theme, left, leftY, false, false, leftFrame, clip);
        }
        if (drawRight) {
            overlays(g, theme, right, rightY, true, mirror, rightFrame, clip);
        }
        RenderSystem.disableBlend();
    }

    /**
     * Frost, soot and glow creeping onto the ends of the belt (drawn with the belt, under its items). The overlays of the
     * belt of the theme hold {@link #BELT_STAGES} stages one below the other, each reaching further towards the middle; the stage follows
     * the strength of the crystals (frost) or of the soot (soot and glow): at full strength both sides nearly meet. The next stage fades
     * in between two. The left half (up to the middle of the box) follows the left orb, the right half the right one.
     */
    public static void beltEnds(GuiGraphics g, Layout l) {
        if (!leftFrame.any() && !rightFrame.any() || !HudscopeConfig.temperatureBeltEffects()) {
            return;
        }
        Theme theme = ThemeManager.active();
        ThemePart[] fx = l.skillRow() ? ThemePart.BELT_OVERLAYS : ThemePart.BELT_FLAT_OVERLAYS;
        int half = Layout.BELT_WIDTH / 2;
        ThemeDraw.Clip all = l.beltClip();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int side = 0; side < 2; side++) {
            FrameFx f = side == 0 ? leftFrame : rightFrame;
            ThemeDraw.Clip clip = all.and(side == 0 ? new ThemeDraw.Clip(ThemeDraw.Clip.NONE.x0(), ThemeDraw.Clip.NONE.y0(), half, ThemeDraw.Clip.NONE.y1())
                    : new ThemeDraw.Clip(half, ThemeDraw.Clip.NONE.y0(), ThemeDraw.Clip.NONE.x1(), ThemeDraw.Clip.NONE.y1()));
            // frost, soot, glow, lava, icicles
            float[] reach = {f.frost(), f.soot(), f.glow() > 0f ? f.soot() : 0f, f.lava(), f.beltIcicles()};
            for (int i = 0; i < fx.length; i++) {
                Graphic overlay = theme.overlay(fx[i], false);
                if (reach[i] <= 0f || overlay == null) {
                    continue;
                }
                int color = i == 2 ? f.glowColor() : i == 3 ? f.lavaTint() : 0xFFFFFFFF;
                float alpha = i == 2 ? f.glow() : i == 3 ? f.lavaAlpha() / Math.min(1f, f.lava() * 3f) : 1f;
                float stage = reach[i] * (BELT_STAGES - 1);
                int low = Math.min(BELT_STAGES - 1, (int) stage);
                float next = stage - low;
                // the first stage fades in from nothing
                float first = Math.min(1f, reach[i] * BELT_STAGES);
                beltStage(g, overlay, l, clip, low, color, alpha * first);
                if (next > 0f && low + 1 < BELT_STAGES) {
                    beltStage(g, overlay, l, clip, low + 1, color, alpha * next);
                }
            }
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    private static void beltStage(GuiGraphics g, Graphic overlay, Layout l, ThemeDraw.Clip clip, int stage, int color, float alpha) {
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, Mth.clamp(alpha, 0f, 1f));
        ThemeDraw.canvas(g, overlay, l.beltLeft(), l.beltTop(), clip, stage, overlay.height() / BELT_STAGES);
    }

    /** @param right the right orb; @param mirrored its frame is the left one mirrored */
    private static void overlays(GuiGraphics g, Theme theme, int x, int y, boolean right, boolean mirrored, FrameFx fx, ThemeDraw.Clip clip) {
        if (!fx.any()) {
            return;
        }
        if (fx.soot() > 0f) {
            tinted(g, theme.overlay(ThemePart.ORB_FRAME_SOOT, right), x, y, mirrored, clip, 0xFFFFFFFF, fx.soot());
        }
        if (fx.glow() > 0f) {
            tinted(g, theme.overlay(ThemePart.ORB_FRAME_GLOW, right), x, y, mirrored, clip, fx.glowColor(), fx.glow());
        }
        if (fx.lavaAlpha() > 0f) {
            tinted(g, theme.overlay(ThemePart.ORB_FRAME_LAVA, right), x, y, mirrored, clip, fx.lavaTint(), fx.lavaAlpha());
        }
        if (fx.frost() > 0f) {
            tinted(g, theme.overlay(ThemePart.ORB_FRAME_FROST, right), x, y, mirrored, clip, 0xFFFFFFFF, fx.frost());
        }
        if (fx.icicles() > 0f) {
            tinted(g, theme.overlay(ThemePart.ORB_FRAME_ICICLES, right), x, y, mirrored, clip, 0xFFFFFFFF, fx.icicles());
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    /** One overlay of a frame with the shader colour, drawn at once; nothing if the theme has none. */
    private static void tinted(GuiGraphics g, Graphic overlay, int x, int y, boolean mirrored, ThemeDraw.Clip clip, int color, float alpha) {
        if (overlay == null) {
            return;
        }
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, Mth.clamp(alpha, 0f, 1f));
        ThemeDraw.quad(g, overlay, x, y, FRAME_SIZE, clip, mirrored);
    }

    // ------------------------------------------------------------------------------------------------ numbers

    /** The numbers of the left orb, the right one or both, unless they are switched off. */
    public static void numbers(GuiGraphics g, Font font, Layout l, HudState s, boolean left, boolean right) {
        if (HudscopeConfig.showNumbers()) {
            g.drawManaged(() -> drawNumbers(g, font, l, s, left, right));
        }
    }

    /** current/max in the middle of each orb, "+N" for absorption below, with a dark outline (one batch). */
    private static void drawNumbers(GuiGraphics g, Font font, Layout l, HudState s, boolean left, boolean right) {
        if (left) {
            String health = Mth.ceil(s.health()) + "/" + Mth.ceil(s.maxHealth());
            if (s.absorption() > 0f) {
                centered(g, font, health, l.leftOrbX(), l.leftOrbY() - 8, OrbStyle.TEXT);
                centered(g, font, "+" + Mth.ceil(s.absorption()), l.leftOrbX(), l.leftOrbY() + 2, OrbStyle.TEXT_ABSORPTION);
            } else {
                centered(g, font, health, l.leftOrbX(), l.leftOrbY() - 3, OrbStyle.TEXT);
            }
        }
        if (right) {
            HudState.Mana mana = s.mana();
            String text = mana.present() ? manaText(mana) : Mth.ceil(s.food() - 0.001f) + "/20";
            centered(g, font, text, l.rightOrbX(), l.rightOrbY() - 3, OrbStyle.TEXT);
        }
    }

    /**
     * Whole numbers only: current and maximum are both rounded down, so a full orb shows "112/112" with 112.5 maximum mana.
     * From 1000 on they are shortened ("1.2k", "15k"). The current mana reads like at RunelessRPG's own bar; that bar shows
     * the maximum with decimals. In debt (red orb) the number is never above -1.
     */
    static String manaText(HudState.Mana mana) {
        long current = wholeMana(mana.current() * mana.displayFactor());
        long max = wholeMana(mana.max() * mana.displayFactor());
        return shortNumber(mana.current() < 0f ? Math.min(current, -1) : current) + "/" + shortNumber(max);
    }

    /** Rounded down; the tolerance keeps 111.99999 (floating point error) at 112. */
    private static long wholeMana(double value) {
        return (long) Math.floor(value + 0.001);
    }

    private static String shortNumber(long n) {
        long amount = Math.abs(n);
        String sign = n < 0 ? "-" : "";
        if (amount < 1000) {
            return sign + amount;
        }
        long tenths = amount / 100;
        return sign + amount / 1000 + (amount < 10_000 && tenths % 10 != 0 ? "." + tenths % 10 : "") + "k";
    }

    /**
     * Text centred on the middle of pixel {@code x} (the orb centre). {@code Font.width} counts one pixel of spacing after
     * the last glyph, so the visible text is one pixel narrower.
     */
    private static void centered(GuiGraphics g, Font font, String text, int x, int y, int color) {
        int left = x + 1 - font.width(text) / 2;
        for (int i = 0; i < 4; i++) {
            g.drawString(font, text, left + (i == 0 ? -1 : i == 1 ? 1 : 0), y + (i == 2 ? -1 : i == 3 ? 1 : 0), OrbStyle.TEXT_OUTLINE, false);
        }
        g.drawString(font, text, left, y, color, false);
    }
}
