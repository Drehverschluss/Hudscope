package com.drehverschluss.hudscope.theme;

/**
 * Every graphic a theme can have, with its file name in the theme folder ({@code assets/<ns>/hudscope_themes/<id>/<file>.png}) and its
 * size. Three kinds:
 * <ul>
 *     <li>{@link Kind#FIXED}: exactly this size;</li>
 *     <li>{@link Kind#CANVAS} (belt, flat belt, orb frame): at least this box, larger with decorations around it; where the box sits in
 *     the canvas says the {@code theme.json};</li>
 *     <li>{@link Kind#OVERLAY} (Cold Sweat): as wide as the canvas they belong to and {@link #stages} times as high; they always come
 *     from the same theme as their canvas, never from a fallback theme.</li>
 * </ul>
 */
public enum ThemePart {
    BELT("belt", 332, 67),
    BELT_FLAT("belt_flat", 332, 44),
    ORB_FRAME("orb_frame", 81, 81),
    CASTBAR("castbar", 122, 9),
    XP_DIVIDER_ENGRAVED("xp_divider_engraved", 230, 7),
    XP_DIVIDER_BRONZE("xp_divider_bronze", 230, 7),
    XP_DIVIDER_PLAIN("xp_divider_plain", 230, 7),
    SKILL_FRAME("skill_frame", 24, 23),
    SKILL_FRAME_EMPTY("skill_frame_empty", 24, 23),
    HOTBAR_SELECTION("hotbar_selection", 26, 26),
    HOTBAR_SOCKET_CORNERS("hotbar_socket_corners", 24, 24),
    ARMOR_SHIELD("armor_shield", 26, 29),
    ARMOR_SHIELD_TOUGH("armor_shield_tough", 26, 29),
    LEVEL_MEDALLION("level_medallion", 26, 26),
    LEVEL_MEDALLION_RING("level_medallion_ring", 26, 26),
    LEVEL_MEDALLION_FILL("level_medallion_fill", 26, 26),
    LEVEL_MEDALLION_FILL_TOP("level_medallion_fill_top", 26, 26),
    EFFECT_FRAME("effect_frame", 24, 24),
    EFFECT_FRAME_TINT("effect_frame_tint", 24, 24),

    ORB_FRAME_FROST("overlays/orb_frame_frost", ORB_FRAME, 1),
    ORB_FRAME_ICICLES("overlays/orb_frame_icicles", ORB_FRAME, 1),
    ORB_FRAME_SOOT("overlays/orb_frame_soot", ORB_FRAME, 1),
    ORB_FRAME_GLOW("overlays/orb_frame_glow", ORB_FRAME, 1),
    ORB_FRAME_LAVA("overlays/orb_frame_lava", ORB_FRAME, 1),
    BELT_FROST("overlays/belt_frost", BELT, 10),
    BELT_SOOT("overlays/belt_soot", BELT, 10),
    BELT_GLOW("overlays/belt_glow", BELT, 10),
    BELT_LAVA("overlays/belt_lava", BELT, 10),
    BELT_ICICLES("overlays/belt_icicles", BELT, 10),
    BELT_FLAT_FROST("overlays/belt_flat_frost", BELT_FLAT, 10),
    BELT_FLAT_SOOT("overlays/belt_flat_soot", BELT_FLAT, 10),
    BELT_FLAT_GLOW("overlays/belt_flat_glow", BELT_FLAT, 10),
    BELT_FLAT_LAVA("overlays/belt_flat_lava", BELT_FLAT, 10),
    BELT_FLAT_ICICLES("overlays/belt_flat_icicles", BELT_FLAT, 10);

    public enum Kind { FIXED, CANVAS, OVERLAY }

    /** Overlays of the orb frame, in drawing order: soot, glow, lava, frost, icicles. */
    public static final ThemePart[] FRAME_OVERLAYS = {ORB_FRAME_SOOT, ORB_FRAME_GLOW, ORB_FRAME_LAVA, ORB_FRAME_FROST, ORB_FRAME_ICICLES};
    /** Overlays of the belt ends: frost, soot, glow, lava, icicles. */
    public static final ThemePart[] BELT_OVERLAYS = {BELT_FROST, BELT_SOOT, BELT_GLOW, BELT_LAVA, BELT_ICICLES};
    public static final ThemePart[] BELT_FLAT_OVERLAYS = {BELT_FLAT_FROST, BELT_FLAT_SOOT, BELT_FLAT_GLOW, BELT_FLAT_LAVA, BELT_FLAT_ICICLES};

    private final String file;
    private final int width;
    private final int height;
    private final ThemePart base;
    private final int stages;

    ThemePart(String file, int width, int height) {
        this.file = file;
        this.width = width;
        this.height = height;
        this.base = null;
        this.stages = 1;
    }

    ThemePart(String file, ThemePart base, int stages) {
        this.file = file;
        this.width = base.width;
        this.height = base.height;
        this.base = base;
        this.stages = stages;
    }

    /** Path in the theme folder without {@code .png}. */
    public String file() {
        return file;
    }

    /** Size of the box (fixed graphics: their size). */
    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public Kind kind() {
        if (base != null) {
            return Kind.OVERLAY;
        }
        return this == BELT || this == BELT_FLAT || this == ORB_FRAME ? Kind.CANVAS : Kind.FIXED;
    }

    /** The canvas an overlay belongs to; null for the others. */
    public ThemePart base() {
        return base;
    }

    /** Stages of an overlay, one below the other. */
    public int stages() {
        return stages;
    }
}
