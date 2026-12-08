package com.drehverschluss.hudscope.hud.orb;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudscopeConfig;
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
        fills(g, l.leftOrbX() - QUAD_CENTER, l.rightOrbX() - QUAD_CENTER, y, left, right);
        frames(g, l);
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
        liquid(LEFT_LIQUID, seconds, dt, LIFE_TOTAL.change(), new Liquid.Levels(liquidRows, goldRows, trailRows, 0f, preview.liquidRows(), 0f));
        return new OrbView(LEFT_LIQUID.columns, LEFT_LIQUID.bubbles(), LEFT_LIQUID.spot, pulse(lifePulseAmount, time), 0f, -1,
                grooveEnd, grooveLineEnd, 0f, preview,
                lifeStyle(s.heart()), OrbStyle.SATURATION, grooveColor, OrbStyle.GROOVE_SATURATION);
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
        liquid(RIGHT_LIQUID, seconds, dt, RIGHT.change(),
                new Liquid.Levels(liquidRows, liquidRows, trailRows, lineRows, preview.liquidRows(), preview.lineRow()));
        return new OrbView(RIGHT_LIQUID.columns, RIGHT_LIQUID.bubbles(), RIGHT_LIQUID.spot, 0f, flash, 1,
                grooveEnd, 0f, pulse(staminaPulseAmount, time), preview,
                style, OrbStyle.SATURATION, grooveColor, OrbStyle.GROOVE_SATURATION);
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

    /** The frame graphic over both orbs; the right one is the same sprite mirrored (u swapped). */
    private static void frames(GuiGraphics g, Layout l) {
        int y = l.orbY() - FRAME_CENTER;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blitSprite(FRAME, l.leftOrbX() - FRAME_CENTER, y, FRAME_SIZE, FRAME_SIZE);
        TextureAtlasSprite sprite = Minecraft.getInstance().getGuiSprites().getSprite(FRAME);
        int x = l.rightOrbX() - FRAME_CENTER;
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder bb = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        bb.addVertex(m, x, y, 0f).setUv(sprite.getU1(), sprite.getV0());
        bb.addVertex(m, x, y + FRAME_SIZE, 0f).setUv(sprite.getU1(), sprite.getV1());
        bb.addVertex(m, x + FRAME_SIZE, y + FRAME_SIZE, 0f).setUv(sprite.getU0(), sprite.getV1());
        bb.addVertex(m, x + FRAME_SIZE, y, 0f).setUv(sprite.getU0(), sprite.getV0());
        BufferUploader.drawWithShader(bb.buildOrThrow());
        RenderSystem.disableBlend();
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
