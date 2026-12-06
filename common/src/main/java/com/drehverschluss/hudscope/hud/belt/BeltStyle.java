package com.drehverschluss.hudscope.hud.belt;

import com.drehverschluss.hudscope.state.HudState;

/** All colours of the belt in one place (ARGB, alpha always 255). */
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

    // ---- numbers
    public static final int LEVEL_TEXT = 0xFF80FF20;
    public static final int ARMOR_TEXT = 0xFFFFFFFF;

    private BeltStyle() {}

    /** Frame colour of a filled skill slot, by where the spell comes from. */
    public static int skillFrame(HudState.Skills.Origin origin) {
        return switch (origin) {
            case CLASS -> 0xFFB478FF;
            case WEAPON -> 0xFF6EA5FF;
            case RELIC -> 0xFFF0C864;
            case ARMOR -> 0xFFD7DCE6;
            case UNKNOWN -> 0xFF8C8C8C;
        };
    }
}
