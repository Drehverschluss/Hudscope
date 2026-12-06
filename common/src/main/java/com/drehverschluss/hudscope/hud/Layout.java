package com.drehverschluss.hudscope.hud;

/**
 * All measures of the HUD (layout variant A, measurement list {@code Hudscope-Grafik-Massliste.md}) in GUI pixels, in
 * one place. Reference point: {@code cx} = middle of the screen ({@code guiWidth / 2}), {@code h} = bottom edge
 * ({@code guiHeight}); "up" values count from the bottom edge. A new {@code Layout} is made every frame, so window size
 * and GUI scale changes apply at once.
 *
 * @param cx       middle of the screen
 * @param h        bottom edge of the screen
 * @param skillRow the belt has the skill row (Spell Engine); false: flat belt without it
 * @param creative creative layout: belt only (no orbs, no XP bar, no armor, no level)
 */
public record Layout(int cx, int h, boolean skillRow, boolean creative) {
    // ---- orbs (part 1 and 2): centres at (cx -/+ 158, h - 38)
    public static final int ORB_OFFSET_X = 158;
    public static final int ORB_CENTER_UP = 38;
    /** Liquid of the orb, diameter 56. */
    public static final int ORB_FILL_RADIUS = 28;
    /** Glass rim r 28-30, metal web r 30-32. */
    public static final int ORB_GLASS_RADIUS = 30;
    public static final int ORB_WEB_RADIUS = 32;
    /** Groove (ring) r 32-36, open on the outer half only. */
    public static final int GROOVE_INNER_RADIUS = 32;
    public static final int GROOVE_OUTER_RADIUS = 36;
    /** Outer rim of the frame r 36-38 (diameter 76; claws may reach r 40). */
    public static final int ORB_FRAME_RADIUS = 38;

    // ---- belt (part 3): 260 x 57, 36 high without the skill row
    public static final int BELT_WIDTH = 260;
    public static final int BELT_HEIGHT = 57;
    public static final int BELT_HEIGHT_FLAT = 36;

    // ---- skill slots (part 7, 8): 18 x 18 in a 20 px grid above the hotbar slots
    public static final int SKILL_X = -89;
    public static final int SKILL_UP = 51;
    public static final int SKILL_SIZE = 18;
    public static final int SLOT_PITCH = 20;

    // ---- XP bar (part 10): 182 x 5, fill 180 x 3 at +1/+1
    public static final int XP_X = -91;
    public static final int XP_UP = 29;
    public static final int XP_WIDTH = 182;
    public static final int XP_HEIGHT = 5;

    // ---- hotbar (part 4, 5): 182 x 22, items at cx - 88 + 20 i, h - 19, selection 24 x 24
    public static final int HOTBAR_X = -91;
    public static final int HOTBAR_UP = 22;
    public static final int HOTBAR_WIDTH = 182;
    public static final int HOTBAR_HEIGHT = 22;
    public static final int HOTBAR_ITEM_X = -88;
    public static final int HOTBAR_ITEM_UP = 19;
    public static final int SELECTION_X = -92;
    public static final int SELECTION_UP = 23;
    public static final int SELECTION_SIZE = 24;

    // ---- offhand (part 6): 22 x 22, item at cx - 115, h - 20
    public static final int OFFHAND_X = -118;
    public static final int OFFHAND_UP = 23;
    public static final int OFFHAND_SIZE = 22;
    public static final int OFFHAND_ITEM_X = -115;
    public static final int OFFHAND_ITEM_UP = 20;

    // ---- armor shield (part 11) 15 x 17, toughness plate (part 12) 16 x 11, level medallion (part 13) 20 x 20
    public static final int SHIELD_X = -126;
    public static final int SHIELD_UP = 53;
    /** Flat belt: the shield stands on the offhand slot row and reaches 5 px above the belt (own choice, phase 2). */
    public static final int SHIELD_UP_FLAT = 41;
    public static final int SHIELD_WIDTH = 15;
    public static final int SHIELD_HEIGHT = 17;
    public static final int TOUGHNESS_X = -109;
    public static final int TOUGHNESS_UP = 50;
    public static final int TOUGHNESS_UP_FLAT = 35;
    public static final int TOUGHNESS_WIDTH = 16;
    public static final int TOUGHNESS_HEIGHT = 11;
    public static final int MEDALLION_X = 101;
    public static final int MEDALLION_UP = 53;
    /** Flat belt: right of the hotbar, inside the belt. */
    public static final int MEDALLION_UP_FLAT = 33;
    public static final int MEDALLION_SIZE = 20;

    // ---- above the belt (parts 14-16; drawn from phase 5/6)
    public static final int ROLL_X = -110;
    public static final int ROLL_UP = 65;
    public static final int ROLL_SIZE = 7;
    public static final int ROLL_PITCH = 11;
    public static final int CASTBAR_X = -61;
    public static final int CASTBAR_UP = 67;
    public static final int CASTBAR_WIDTH = 122;
    public static final int CASTBAR_HEIGHT = 7;
    public static final int RESOURCE_X = 83;
    public static final int RESOURCE_UP = 68;
    public static final int RESOURCE_WIDTH = 5;
    public static final int RESOURCE_HEIGHT = 8;
    public static final int RESOURCE_PITCH = 6;

    // ---- effects above the orbs (parts 17, 18; drawn from phase 7)
    public static final int EFFECTS_UP = 80;
    public static final int EFFECT_PITCH = 18;
    public static final int EFFECT_ROW_PITCH = 27;
    public static final int EFFECTS_PER_ROW = 4;

    /**
     * Height for {@code Gui.leftHeight/rightHeight}: vanilla draws the item name at {@code h - max(height, 59)} and the
     * action bar 9 px higher, so both sit above the HUD (phase 1: 81 with the skill row, cast bar line at h - 67).
     */
    public static final int TEXT_HEIGHT = 81;
    /** Flat belt: everything above the belt moves down by 57 - 36 = 21. */
    public static final int TEXT_HEIGHT_FLAT = TEXT_HEIGHT - (BELT_HEIGHT - BELT_HEIGHT_FLAT);
    /** Creative: vanilla draws the item name 14 px lower (not for the action bar), so the height grows by 14. */
    public static final int CREATIVE_ITEM_NAME_SHIFT = 14;

    public static Layout of(int guiWidth, int guiHeight, boolean skillRow, boolean creative) {
        return new Layout(guiWidth / 2, guiHeight, skillRow, creative);
    }

    public int beltHeight() {
        return skillRow ? BELT_HEIGHT : BELT_HEIGHT_FLAT;
    }

    public int beltLeft() {
        return cx - BELT_WIDTH / 2;
    }

    public int beltTop() {
        return h - beltHeight();
    }

    public int leftOrbX() {
        return cx - ORB_OFFSET_X;
    }

    public int rightOrbX() {
        return cx + ORB_OFFSET_X;
    }

    public int orbY() {
        return h - ORB_CENTER_UP;
    }

    public int skillX(int slot) {
        return cx + SKILL_X + slot * SLOT_PITCH;
    }

    public int skillY() {
        return h - SKILL_UP;
    }

    public int xpX() {
        return cx + XP_X;
    }

    public int xpY() {
        return h - XP_UP;
    }

    public int hotbarX() {
        return cx + HOTBAR_X;
    }

    public int hotbarY() {
        return h - HOTBAR_UP;
    }

    public int hotbarItemX(int slot) {
        return cx + HOTBAR_ITEM_X + slot * SLOT_PITCH;
    }

    public int hotbarItemY() {
        return h - HOTBAR_ITEM_UP;
    }

    public int selectionX(int slot) {
        return cx + SELECTION_X + slot * SLOT_PITCH;
    }

    public int selectionY() {
        return h - SELECTION_UP;
    }

    public int offhandX() {
        return cx + OFFHAND_X;
    }

    public int offhandY() {
        return h - OFFHAND_UP;
    }

    public int offhandItemX() {
        return cx + OFFHAND_ITEM_X;
    }

    public int offhandItemY() {
        return h - OFFHAND_ITEM_UP;
    }

    public int shieldX() {
        return cx + SHIELD_X;
    }

    public int shieldY() {
        return h - (skillRow ? SHIELD_UP : SHIELD_UP_FLAT);
    }

    public int toughnessX() {
        return cx + TOUGHNESS_X;
    }

    public int toughnessY() {
        return h - (skillRow ? TOUGHNESS_UP : TOUGHNESS_UP_FLAT);
    }

    public int medallionX() {
        return cx + MEDALLION_X;
    }

    public int medallionY() {
        return h - (skillRow ? MEDALLION_UP : MEDALLION_UP_FLAT);
    }

    /** Value for {@code Gui.leftHeight/rightHeight} in this layout. */
    public int textHeight() {
        return (skillRow ? TEXT_HEIGHT : TEXT_HEIGHT_FLAT) + (creative ? CREATIVE_ITEM_NAME_SHIFT : 0);
    }
}
