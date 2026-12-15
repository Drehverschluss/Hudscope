package com.drehverschluss.hudscope.hud.orb;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.OrbEffects;
import com.drehverschluss.hudscope.hud.Layout;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.state.HudState;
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
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Draws both orbs with their grooves, the orb frames and the numbers (phase 3). Order: liquid and groove (core shader
 * {@code hudscope:orb}, one quad per orb; fallback {@link OrbPixels}) → frame graphic {@code hudscope:hud/orb_frame}
 * (the right one mirrored) → numbers. Animations run on the real time of the renderer ({@link Gauge}, {@link Liquid}).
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
    public static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/orb_frame");
    /** Temperature overlays of the frame (81 x 81 like it, mirrored on the right): frost, icicles, soot, glow (grey, tinted here). */
    public static final ResourceLocation FRAME_FROST = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/orb_frame_frost");
    public static final ResourceLocation FRAME_ICICLES = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/orb_frame_icicles");
    public static final ResourceLocation FRAME_SOOT = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/orb_frame_soot");
    public static final ResourceLocation FRAME_GLOW = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/orb_frame_glow");
    /** Lava in cracks of the frame (in colour; redder from the damage threshold on). */
    public static final ResourceLocation FRAME_LAVA = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud/orb_frame_lava");
    /**
     * The same creeping from the orbs onto both ends of the belt: own textures as large as the belt (wider than 2:1, so not in the GUI
     * atlas, like the belt itself); the left half follows the left orb, the right half the right one.
     */
    private static final ResourceLocation[] BELT_FX = {beltTexture("belt_frost"), beltTexture("belt_soot"), beltTexture("belt_glow"),
            beltTexture("belt_lava"), beltTexture("belt_icicles")};
    /** Stages in the belt textures (Konzept/Werkzeuge/BeltOverlays.java). */
    static final int BELT_STAGES = 10;
    private static final ResourceLocation[] BELT_FLAT_FX = {beltTexture("belt_flat_frost"), beltTexture("belt_flat_soot"),
            beltTexture("belt_flat_glow"), beltTexture("belt_flat_lava"), beltTexture("belt_flat_icicles")};

    /** Liquid and groove quad: 71 x 71 GUI pixels, the orb centre is pixel 35 (groove outer edge r 35.5). */
    static final int QUAD_SIZE = 71;
    static final int QUAD_CENTER = 35;
    /** The frame graphic: 81 x 81, centre = pixel 40. */
    static final int FRAME_SIZE = 81;
    static final int FRAME_CENTER = 40;

    /** Groove fill from 55 degrees (bottom, above the claw) to 175 degrees (just before the top). */
    static final float GROOVE_START = 55f;
    static final float GROOVE_SPAN = 120f;
    /** End angle for a full groove: a little past 175, so the last pixel row under the end cap is filled too. */
    static final float GROOVE_FULL = 176f;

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
    private static boolean warned;
    private static boolean shaderFailed;

    private OrbRenderer() {}

    public static void render(GuiGraphics g, Font font, Layout l, HudState s) {
        long now = Util.getMillis();
        float dt = lastFrame == 0 ? 0f : Mth.clamp((now - lastFrame) / 1000f, 0f, 0.25f);
        lastFrame = now;
        double seconds = (now - START) / 1000.0;
        float time = ((now - START) % PULSE_MS) / 1000f;
        MOTION.update(dt);
        boolean trail = HudscopeConfig.damageTrail();

        previewNow = previewStrength(s.preview(), dt);
        OrbView left = leftView(s, now, dt, time, seconds, trail);
        OrbView right = rightView(s, now, dt, time, seconds, trail);
        int y = l.orbY() - QUAD_CENTER;
        beltEnds(g, l);
        fills(g, l.leftOrbX() - QUAD_CENTER, l.rightOrbX() - QUAD_CENTER, y, left, right);
        frames(g, l);
        if (leftBoil > 0f || rightBoil > 0f) {
            g.drawManaged(() -> {
                steam(g, l.leftOrbX(), l.orbY(), leftBoil, seconds, 0);
                steam(g, l.rightOrbX(), l.orbY(), rightBoil, seconds, 1);
            });
        }
        if (HudscopeConfig.showNumbers()) {
            g.drawManaged(() -> numbers(g, font, l, s));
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
        return level >= 0.999f ? GROOVE_FULL : GROOVE_START + level * GROOVE_SPAN;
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

    private static void fills(GuiGraphics g, int leftX, int rightX, int y, OrbView left, OrbView right) {
        ShaderInstance shader = shaderFailed ? null : ClientServices.HUD.orbShader();
        if (shader != null) {
            warned = false;
            try {
                g.flush();
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShader(() -> shader);
                quad(g, shader, leftX, y, left);
                quad(g, shader, rightX, y, right);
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
            OrbPixels.draw(g, leftX, y, left);
            OrbPixels.draw(g, rightX, y, right);
        });
    }

    private static String problem() {
        if (shaderFailed) {
            return "drawing with it failed before";
        }
        String problem = ClientServices.HUD.orbShaderProblem();
        return problem != null ? problem : "no shader registered";
    }

    private static void quad(GuiGraphics g, ShaderInstance shader, int x, int y, OrbView v) {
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
        color(shader, "GrooveEmpty", OrbStyle.GROOVE_EMPTY);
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
     * The frame graphic over both orbs; the right one is the same sprite mirrored (u swapped). Then the temperature overlays on each
     * frame (under the numbers and the steam): soot, glow, frost, icicles.
     */
    private static void frames(GuiGraphics g, Layout l) {
        int y = l.orbY() - FRAME_CENTER;
        int left = l.leftOrbX() - FRAME_CENTER;
        int right = l.rightOrbX() - FRAME_CENTER;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blitSprite(FRAME, left, y, FRAME_SIZE, FRAME_SIZE);
        sprite(g, FRAME, right, y, true);
        overlays(g, left, y, false, leftFrame);
        overlays(g, right, y, true, rightFrame);
        RenderSystem.disableBlend();
    }

    /**
     * Frost, soot and glow creeping onto the ends of the belt (drawn on the belt, under the frames and the items). The textures hold
     * {@link #BELT_STAGES} stages one below the other, each reaching further towards the middle; the stage follows the strength of the
     * crystals (frost) or of the soot (soot and glow): at full strength both sides nearly meet. The next stage fades in between two.
     */
    private static void beltEnds(GuiGraphics g, Layout l) {
        if (!leftFrame.any() && !rightFrame.any() || !HudscopeConfig.temperatureBeltEffects()) {
            return;
        }
        ResourceLocation[] fx = l.skillRow() ? BELT_FX : BELT_FLAT_FX;
        int half = Layout.BELT_WIDTH / 2;
        int h = l.beltHeight();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int side = 0; side < 2; side++) {
            FrameFx f = side == 0 ? leftFrame : rightFrame;
            // frost, soot, glow, lava, icicles
            float[] reach = {f.frost(), f.soot(), f.glow() > 0f ? f.soot() : 0f, f.lava(), f.beltIcicles()};
            for (int i = 0; i < fx.length; i++) {
                if (reach[i] <= 0f) {
                    continue;
                }
                int color = i == 2 ? f.glowColor() : i == 3 ? f.lavaTint() : 0xFFFFFFFF;
                float alpha = i == 2 ? f.glow() : i == 3 ? f.lavaAlpha() / Math.min(1f, f.lava() * 3f) : 1f;
                float stage = reach[i] * (BELT_STAGES - 1);
                int low = Math.min(BELT_STAGES - 1, (int) stage);
                float next = stage - low;
                // the first stage fades in from nothing
                float first = Math.min(1f, reach[i] * BELT_STAGES);
                beltStage(g, fx[i], l, side, half, h, low, color, alpha * first);
                if (next > 0f && low + 1 < BELT_STAGES) {
                    beltStage(g, fx[i], l, side, half, h, low + 1, color, alpha * next);
                }
            }
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    private static void beltStage(GuiGraphics g, ResourceLocation texture, Layout l, int side, int half, int h, int stage, int color, float alpha) {
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, Mth.clamp(alpha, 0f, 1f));
        g.blit(texture, l.beltLeft() + side * half, l.beltTop(), side * half, stage * h, half, h, Layout.BELT_WIDTH, h * BELT_STAGES);
    }

    private static ResourceLocation beltTexture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "textures/gui/hud/" + name + ".png");
    }

    private static void overlays(GuiGraphics g, int x, int y, boolean mirrored, FrameFx fx) {
        if (!fx.any()) {
            return;
        }
        if (fx.soot() > 0f) {
            tinted(g, FRAME_SOOT, x, y, mirrored, 0xFFFFFFFF, fx.soot());
        }
        if (fx.glow() > 0f) {
            tinted(g, FRAME_GLOW, x, y, mirrored, fx.glowColor(), fx.glow());
        }
        if (fx.lavaAlpha() > 0f) {
            tinted(g, FRAME_LAVA, x, y, mirrored, fx.lavaTint(), fx.lavaAlpha());
        }
        if (fx.frost() > 0f) {
            tinted(g, FRAME_FROST, x, y, mirrored, 0xFFFFFFFF, fx.frost());
        }
        if (fx.icicles() > 0f) {
            tinted(g, FRAME_ICICLES, x, y, mirrored, 0xFFFFFFFF, fx.icicles());
        }
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
    }

    private static void tinted(GuiGraphics g, ResourceLocation id, int x, int y, boolean mirrored, int color, float alpha) {
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, Mth.clamp(alpha, 0f, 1f));
        sprite(g, id, x, y, mirrored);
    }

    /** One 81 x 81 frame sprite of the GUI atlas, mirrored by swapping u; drawn at once with the shader colour in effect. */
    private static void sprite(GuiGraphics g, ResourceLocation id, int x, int y, boolean mirrored) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getGuiSprites().getSprite(id);
        float u0 = mirrored ? sprite.getU1() : sprite.getU0();
        float u1 = mirrored ? sprite.getU0() : sprite.getU1();
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(m, x, y, 0f).setUv(u0, sprite.getV0());
        bb.addVertex(m, x, y + FRAME_SIZE, 0f).setUv(u0, sprite.getV1());
        bb.addVertex(m, x + FRAME_SIZE, y + FRAME_SIZE, 0f).setUv(u1, sprite.getV1());
        bb.addVertex(m, x + FRAME_SIZE, y, 0f).setUv(u1, sprite.getV0());
        BufferUploader.drawWithShader(bb.buildOrThrow());
    }

    // ------------------------------------------------------------------------------------------------ numbers

    /** current/max in the middle of each orb, "+N" for absorption below, with a dark outline (one batch). */
    private static void numbers(GuiGraphics g, Font font, Layout l, HudState s) {
        String health = Mth.ceil(s.health()) + "/" + Mth.ceil(s.maxHealth());
        if (s.absorption() > 0f) {
            centered(g, font, health, l.leftOrbX(), l.orbY() - 8, OrbStyle.TEXT);
            centered(g, font, "+" + Mth.ceil(s.absorption()), l.leftOrbX(), l.orbY() + 2, OrbStyle.TEXT_ABSORPTION);
        } else {
            centered(g, font, health, l.leftOrbX(), l.orbY() - 3, OrbStyle.TEXT);
        }
        HudState.Mana mana = s.mana();
        String right = mana.present() ? manaText(mana) : Mth.ceil(s.food() - 0.001f) + "/20";
        centered(g, font, right, l.rightOrbX(), l.orbY() - 3, OrbStyle.TEXT);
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
