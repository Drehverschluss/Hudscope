package com.drehverschluss.hudscope.hud.orb;

/**
 * All colours of the orbs and grooves in one place (ARGB, alpha always 255). The shader and the fallback get them from
 * here; derived shades (steps of the liquid towards the glass, lines of the surface, gold, bubbles, gloss, groove edges) are
 * computed from these.
 *
 * @param top     liquid, bright spot in the lower middle; the body is halfway between top and bottom
 * @param bottom  liquid, towards the glass and the bottom
 * @param surface surface seen from slightly above
 * @param trail   damage trail (the part that was just lost)
 * @param glass   empty glass: the colour of the liquid, but dark and dull
 */
public record OrbStyle(int top, int bottom, int surface, int trail, int glass) {
    // ---- liquids
    public static final OrbStyle LIFE = new OrbStyle(0xFFC41E3A, 0xFF8A1230, 0xFFE8495E, 0xFFF0B8BE, 0xFF4E2030);
    public static final OrbStyle POISON = new OrbStyle(0xFF5DA02E, 0xFF2F6A1E, 0xFF93D25A, 0xFFD6F0C0, 0xFF2A3C24);
    /** Fatal Poison of More RPG Library, which can kill: a much darker green. */
    public static final OrbStyle FATAL_POISON = new OrbStyle(0xFF1F6A2C, 0xFF0E3D1C, 0xFF3F9A4A, 0xFFA8D8AC, 0xFF13241A);
    /** Dark, but still clearly apart from the empty glass. */
    public static final OrbStyle WITHER = new OrbStyle(0xFF4E4656, 0xFF332C3A, 0xFF7E7488, 0xFFB8B0C0, 0xFF1D1922);
    public static final OrbStyle FROST = new OrbStyle(0xFF8CCDE8, 0xFF4B8DB0, 0xFFDDF6FF, 0xFFF4FCFF, 0xFF2C4654);
    public static final OrbStyle HUNGER = new OrbStyle(0xFFD07A28, 0xFF8E4A18, 0xFFF0A850, 0xFFF6D8B0, 0xFF4A3220);
    /** Hunger orb while the Hunger effect is active. */
    public static final OrbStyle HUNGER_EFFECT = new OrbStyle(0xFF7E8C34, 0xFF4E5A20, 0xFFA8B85A, 0xFFDDE4B8, 0xFF343A20);
    public static final OrbStyle MANA = new OrbStyle(0xFF2A62D8, 0xFF173A94, 0xFF5A8CF0, 0xFFC0D4FF, 0xFF202E54);
    /** Mana orb while the player is in mana debt. */
    public static final OrbStyle MANA_DEBT = new OrbStyle(0xFFC02424, 0xFF6E1212, 0xFFE85050, 0xFFF0B0B0, 0xFF421C1E);

    /** Absorption layer on top of the health. */
    public static final int GOLD = 0xFFE0B43A;
    /** Saturation line in the hunger orb (no mana mod). */
    public static final int SATURATION = 0xFFFFE83C;

    // ---- body temperature (Cold Sweat)
    /** Rime, ice crystals and the lower edge of the ice lid. */
    public static final int RIME = 0xFFE8F5FF;
    /** Ice lid over the frozen health, tips of the crystals; cracks are this at 55 %. */
    public static final int ICE = 0xFFA8D9F0;
    /** Flash on damage by cold and by heat. */
    public static final int FLASH_COLD = 0xFFE4F6FF;
    public static final int FLASH_HEAT = 0xFFFF9636;
    /** Steam above the boiling orb and in its empty glass. */
    public static final int STEAM = 0xFFE4E6EE;
    /** Soot growing from the glass inwards; its tips are this mixed with {@link #EMBER} (char). */
    public static final int SOOT = 0xFF1C130D;
    /** Glowing rim, embers in the soot, glowing cracks; the hottest embers and the cracks at the top of their pulse are {@link #EMBER_HOT}. */
    public static final int EMBER = 0xFFFF7A1E;
    public static final int EMBER_HOT = 0xFFFFD45A;
    /** Glowing edges of the frame: orange while it is hot, red from the damage threshold on (the grey overlay is tinted with these). */
    public static final int FRAME_GLOW = 0xFFFF8A2A;
    public static final int FRAME_GLOW_HURT = 0xFFFF3A1E;

    // ---- grooves
    public static final int GROOVE_EMPTY = 0xFF221915;
    public static final int GROOVE_HUNGER = 0xFFE07A26;
    public static final int GROOVE_HUNGER_EFFECT = 0xFF8C9A3A;
    /** Health of the mount while riding; not the orange of the vanilla mount hearts, which is too close to hunger. */
    public static final int GROOVE_MOUNT = 0xFFE8506E;
    /** Saturation as a 2 px line at the inner edge of the hunger groove (the groove is 4 px wide). */
    public static final int GROOVE_SATURATION = 0xFFFFE83C;
    public static final int GROOVE_AIR = 0xFFD8F0FF;
    public static final int GROOVE_STAMINA = 0xFF7ED957;
    /** Stamina while exhausted, until it is full again. */
    public static final int GROOVE_STAMINA_DEPLETED = 0xFFD03A30;

    // ---- numbers
    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_ABSORPTION = 0xFFF2D25C;
    /** Outline of the numbers, so they stay readable on the bright surface and on frost. */
    public static final int TEXT_OUTLINE = 0xFF1A1014;
}
