package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.util.FastColor;
import net.minecraft.world.effect.MobEffectCategory;

/** All colours of the belt in one place (ARGB). */
public final class BeltStyle {
    // ---- fills of the XP groove: first row light, the two rows below darker
    public static final int XP_LIGHT = 0xFF80FF20;
    public static final int XP = 0xFF5AC81E;
    /** Jump strength of the mount, blue like the vanilla jump bar. */
    public static final int JUMP_LIGHT = 0xFF8CB8FF;
    public static final int JUMP = 0xFF4A78D0;
    /** The jump of the mount is on cooldown (camel): the whole groove, purple like the vanilla jump bar. */
    public static final int JUMP_COOLDOWN_LIGHT = 0xFF8A2A72;
    public static final int JUMP_COOLDOWN = 0xFF5E1450;

    /** Mixed into the XP in the medallion when XP come in. */
    public static final int XP_FLASH = 0xFFFFFFFF;

    // ---- numbers
    public static final int LEVEL_TEXT = 0xFF80FF20;
    /** The level on the green fill of the medallion ({@code xp.medallion = FILL}). */
    public static final int LEVEL_TEXT_FILLED = 0xFFFFFFFF;
    public static final int LEVEL_OUTLINE_FILLED = 0xFF0C080A;
    public static final int ARMOR_TEXT = 0xFFFFFFFF;

    // ---- skill slots
    /** Also over artifacts on cooldown. */
    public static final int COOLDOWN_VEIL = 0x98080410;
    public static final int COOLDOWN_TEXT = 0xFFFFFFFF;
    public static final int KEY_TEXT = 0xFFE6DCC8;
    /** Share of white in the frame of the spell being cast. */
    public static final float CASTING_LIGHT = 0.5f;

    // ---- cast bar: colour of the spell school, first row lighter by this share of white
    public static final float CASTBAR_LIGHT = 0.35f;

    /** Stacks of a class resource, number of further roll charges, key for rolling. */
    public static final int SMALL_TEXT = 0xFFFFFFFF;
    /** Stacks of a class resource at its maximum. */
    public static final int STACKS_FULL_TEXT = 0xFFFFD84A;

    /** Brightness of the skill row while the keys go to the hotbar. */
    public static final float BYPASSED = 0.4f;

    // ---- effects
    /** Frames and time bars, as bright as the skill frames. */
    public static final int EFFECT_GOOD = 0xFF7ED957;
    public static final int EFFECT_BAD = 0xFFFF6A5A;
    public static final int EFFECT_NEUTRAL = 0xFFB4B8C0;
    /** Empty part of the time bar. */
    public static final int EFFECT_BAR_EMPTY = 0xFF0E080E;
    public static final int EFFECT_LEVEL_TEXT = 0xFFFFE08A;
    /** A time with two-digit minutes next to another one. */
    public static final int EFFECT_TIME_DARK_TEXT = 0xFFBEB29C;

    private BeltStyle() {}

    /** Blends two colours to an opaque one: {@code share} 0 = {@code a}, 1 = {@code b}. */
    public static int mix(int a, int b, float share) {
        return FastColor.ARGB32.lerp(share, a | 0xFF000000, b | 0xFF000000);
    }

    public static int effect(MobEffectCategory category) {
        return switch (category) {
            case BENEFICIAL -> EFFECT_GOOD;
            case HARMFUL -> EFFECT_BAD;
            case NEUTRAL -> EFFECT_NEUTRAL;
        };
    }

    /** Frame of an effect from a beacon or conduit: opaque, as the world behind a half transparent one changes its colour. */
    public static int paleEffect(int color) {
        return mix(color, 0xFF5F5B64, 0.55f);
    }

    /** Frame colour of a filled skill slot, by where the spell comes from. */
    public static int skillFrame(HudState.Skills.Origin origin) {
        return switch (origin) {
            case CLASS -> 0xFFB478FF;
            case WEAPON -> 0xFF6EA5FF;
            case RELIC -> 0xFFF0C864;
            case ARMOR -> 0xFFD7DCE6;
            case UNKNOWN -> 0xFFB4AA9C;
        };
    }
}
