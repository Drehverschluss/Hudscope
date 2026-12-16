package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import net.minecraft.util.Mth;

/**
 * All measures of the HUD (layout variant A, measurement list {@code Hudscope-Grafik-Massliste.md}, belt 67 px high since
 * phase 7.6) in HUD pixels (= GUI pixels unless {@link HudScale} draws the HUD smaller), in one place. Reference
 * point: {@code cx} = middle of the screen (half the width), {@code h} = bottom edge; "up" values count from the bottom
 * edge. A new {@code Layout} is made every frame, so window size and GUI scale changes apply at once.
 * <p>
 * The HUD is 470 wide (cx - 235 to cx + 234). Everything below the skill row is in the same place with and without it.
 *
 * @param cx       middle of the screen
 * @param h        bottom edge of the screen
 * @param skillRow the belt has the skill row (Spell Engine); false: flat belt without it
 * @param creative creative layout: belt only (no orbs, no XP, no armor, no level)
 * @param belt     how far the decorations of the belt of the theme reach beyond its box (none with {@code theme.decorations = false})
 * @param orb      the same for the left orb frame (the right one is its mirror image)
 * @param crown    how far the belt and everything in its fixed places (skill frames, divider, selection, shield, medallion) reach above
 *                 the upper edge of the belt
 * @param castbar  how far the frame of the cast bar reaches beyond its place
 */
public record Layout(int cx, int h, boolean skillRow, boolean creative, Graphic.Edges belt, Graphic.Edges orb, int crown, Graphic.Edges castbar) {
    // ---- orbs (orb_frame.png 81 x 81): the centre of an orb is the middle of the pixel (cx - 195, h - 41) on the left and
    // (cx + 194, h - 41) on the right (mirrored around cx). Radii from there to pixel centres: liquid r < 27.5 (diameter
    // 55), glass rim 27.5-29.5, bronze ring 29.5-31.5, groove 31.5-35.5 on the outer half from 55 to 175 degrees, outer
    // edge 35.5-36.5, spikes up to r 39, claws to r 40. The frames cover the ends of the belt by 12 px.
    // Liquid, groove, frame and numbers: hud.orb.OrbRenderer.
    public static final int ORB_LEFT_X = -195;
    public static final int ORB_RIGHT_X = 194;
    public static final int ORB_CENTER_UP = 41;
    /** Top of the orb frames. */
    public static final int ORB_UP = 81;
    /** Left end of the left orb without the spikes and claws. */
    public static final int ORB_RING_LEFT = -232;

    // ---- belt graphic with the 18 slots, the offhand slot and the XP groove; the flat one lacks the skill row
    public static final int BELT_WIDTH = 332;
    public static final int BELT_HEIGHT = 67;
    public static final int BELT_HEIGHT_FLAT = 44;
    /** Without the skill row everything above the belt, and the medallion, is this much lower. */
    public static final int FLAT_SHIFT = BELT_HEIGHT - BELT_HEIGHT_FLAT;

    /** Skill slots in the belt. */
    public static final int SKILLS = 9;

    // ---- skill slots in the belt graphic: 24 x 23 every 25 px, skill i above hotbar slot i; inside 18 x 16 at +3/+4, as high as an icon
    public static final int SLOT_X = -112;
    public static final int SLOT_PITCH = 25;
    public static final int SLOT_WIDTH = 24;
    public static final int SLOT_HEIGHT = 23;
    public static final int SLOT_INNER_X = 3;
    public static final int SLOT_INNER_Y = 4;
    public static final int SLOT_INNER_WIDTH = 18;
    public static final int SLOT_INNER_HEIGHT = 16;
    public static final int SKILL_UP = 59;
    /** Items and skill icons (16 x 16) in a slot. */
    public static final int ICON_X = -108;
    public static final int SKILL_ICON_UP = SKILL_UP - SLOT_INNER_Y;
    /** Top of the cooldown number in a skill icon; the key is in the lower right corner, like the count of an item. */
    public static final int COOLDOWN_TEXT_Y = 4;

    // ---- sockets of the hotbar and the offhand in the belt graphic: 24 x 24, inside 18 x 18 at +3/+3, the item in its middle at +4/+4
    public static final int SOCKET_SIZE = 24;
    public static final int SOCKET_INNER = 18;
    /** From the outline of a socket to its item, and from its inside to its item. */
    public static final int SOCKET_MARGIN = 4;
    public static final int SOCKET_INNER_MARGIN = 1;
    public static final int HOTBAR_UP = 29;
    public static final int HOTBAR_ITEM_UP = HOTBAR_UP - SOCKET_MARGIN;

    // ---- selection frame 26 x 26, one pixel around the socket
    public static final int SELECTION_X = -113;
    public static final int SELECTION_UP = HOTBAR_UP + 1;
    public static final int SELECTION_WIDTH = 26;
    public static final int SELECTION_HEIGHT = 26;

    // ---- offhand socket in the belt graphic, level with the hotbar
    public static final int OFFHAND_X = -145;
    public static final int OFFHAND_ITEM_X = OFFHAND_X + SOCKET_MARGIN;
    public static final int OFFHAND_ITEM_UP = HOTBAR_ITEM_UP;

    // ---- fill of the XP groove
    public static final int XP_X = -112;
    public static final int XP_UP = 34;
    public static final int XP_WIDTH = 224;
    public static final int XP_HEIGHT = 3;

    // ---- divider over the whole XP groove with its frame (xp.style = MEDALLION)
    public static final int DIVIDER_X = -115;
    public static final int DIVIDER_UP = 36;
    public static final int DIVIDER_WIDTH = 230;
    public static final int DIVIDER_HEIGHT = 7;

    // ---- armor shield 26 x 29 above the offhand slot; same place with the flat belt, where it rises above the belt
    public static final int SHIELD_X = -147;
    public static final int SHIELD_UP = 60;
    public static final int SHIELD_WIDTH = 26;
    public static final int SHIELD_HEIGHT = 29;
    /** Top of the digits in the shield. */
    public static final int SHIELD_TEXT_Y = 9;

    // ---- level medallion 26 x 26 in the right column, its dark middle is 14 wide
    public static final int MEDALLION_X = 124;
    public static final int MEDALLION_UP = 61;
    public static final int MEDALLION_UP_FLAT = MEDALLION_UP - FLAT_SHIFT;
    public static final int MEDALLION_SIZE = 26;
    /** Top of the digits in the medallion. */
    public static final int MEDALLION_TEXT_Y = 9;
    /** Highest level in Minecraft's font; three digits only fit between the rings in the {@link PixelFont}. */
    public static final int MEDALLION_MAX_LARGE = 99;
    /** Fill of the dark middle: 16 rows from y 5 to 20. */
    public static final int MEDALLION_FILL_ROWS = 16;
    public static final int MEDALLION_FILL_END = 21;

    // ---- combat roll charges (Combat Roll's arrows, 15 x 15): nested into each other in the right column below the medallion,
    // at most 4 (39 px, up to cx + 154). Flat belt: the medallion is there, so they sit in the same column above the belt.
    public static final int ROLL_X = 115;
    public static final int ROLL_UP = 24;
    public static final int ROLL_SIZE = 15;
    public static final int ROLL_UP_FLAT = BELT_HEIGHT_FLAT + 1 + ROLL_SIZE;
    public static final int ROLL_ARROW_SIZE = 13;
    public static final int ROLL_PITCH = 8;
    public static final int ROLLS = 4;
    /** The key for rolling (Combat Roll's key cap, 12 high): above the arrows, with the flat belt to their left. */
    public static final int ROLL_KEY_HEIGHT = 12;
    private static final int ROLL_KEY_MIN_X = 114;
    /** Right edge of the charges and of the class resources. */
    public static final int RIGHT_COLUMN_END = 154;

    // ---- attack indicator (vanilla sprites 18 x 18): in the right column, level with the hotbar slots. If the medallion (flat
    // belt) or the roll charges are there: left of the cast bar, between the belt and the item name (third place of the artifacts).
    public static final int ATTACK_X = 128;
    public static final int ATTACK_UP = 26;
    public static final int ATTACK_SIZE = 18;
    public static final int ATTACK_ABOVE_X = -81;
    public static final int ATTACK_ABOVE_UP = BELT_HEIGHT + ATTACK_SIZE;

    // ---- above the belt: the cast bar line (h - 79 to h - 71), 3 px above the belt. "Up" values for the belt with the skill
    // row; without it everything is FLAT_SHIFT lower.
    public static final int CASTBAR_X = -61;
    public static final int CASTBAR_WIDTH = 122;
    public static final int CASTBAR_HEIGHT = 9;
    public static final int CASTBAR_UP = BELT_HEIGHT + 3 + CASTBAR_HEIGHT;
    /** The fill in the frame of the cast bar. */
    public static final int CASTBAR_FILL_X = 3;
    public static final int CASTBAR_FILL_Y = 3;
    public static final int CASTBAR_FILL_WIDTH = 116;
    public static final int CASTBAR_FILL_HEIGHT = 3;

    // ---- class resources next to the cast bar: effect icon (16 or 18 px), the number of stacks over its lower right corner, the
    // remaining duration to its right. The icons stand 1 px above the belt and reach up to the item name.
    public static final int RESOURCE_X = 71;
    public static final int RESOURCE_BOTTOM_UP = BELT_HEIGHT + 1;
    public static final int RESOURCE_ICON = 16;
    /** Top of the number of stacks, from the lower edge of the icon. */
    public static final int RESOURCE_STACKS_UP = 8;
    /** Remaining duration: distance to the number, width kept free for it ("2M"). */
    public static final int RESOURCE_TEXT_GAP = 2;
    public static final int RESOURCE_TEXT_WIDTH = 9;
    /** Free pixels between two resources. */
    public static final int RESOURCE_GAP = 2;

    // ---- artifacts on cooldown (items 16 x 16): three places left of the cast bar, over the left end of the skill row and right of
    // the shield (which rises above the flat belt). Same lower edge as the class resources.
    public static final int ARTIFACT_X = -116;
    public static final int ARTIFACT_PITCH = 18;
    public static final int ARTIFACTS = 3;
    public static final int ARTIFACT_SIZE = 16;

    // ---- temperature readout (Cold Sweat, hud.TemperatureRenderer): left of the artifacts, its right edge 2 px before them, as high
    // as an item. With the flat belt the shield is there, so it stands above the shield.
    public static final int TEMPERATURE_RIGHT = ARTIFACT_X - 2;
    public static final int TEMPERATURE_SIZE = 16;
    /** Above the shield with the flat belt: lower edge 2 px above it. */
    public static final int TEMPERATURE_BOTTOM_UP_FLAT = SHIELD_UP + 2;

    // ---- effects (hud.effect.EffectBlock): blocks 72 px wide, 4 x 18 without or 3 x 24 with frames. An effect is an icon of 18 px or
    // a frame of 24 px around it, below it the time: as text 5 px high plus outline, or as a bar (with frames inside the frame).
    public static final int EFFECTS_WIDTH = 72;
    public static final int EFFECTS_PER_ROW = 4;
    public static final int EFFECTS_PER_ROW_FRAMED = 3;
    public static final int EFFECT_ICON = 18;
    public static final int EFFECT_FRAME = 24;
    /** The icon in the frame. */
    public static final int EFFECT_FRAME_INSET = 3;
    /** Time with its outline. */
    public static final int EFFECT_TEXT_HEIGHT = 7;
    public static final int EFFECT_BAR_WIDTH = 16;
    public static final int EFFECT_BAR_HEIGHT = 2;
    /** Above the orbs, over the middle of each. The lowest row ends at h - 83, above the spikes; same place with the flat belt and in creative. */
    public static final int EFFECTS_LEFT_X = -230;
    public static final int EFFECTS_RIGHT_X = 158;
    public static final int EFFECTS_BOTTOM_UP = 82;
    /** Beside the orbs: outer end of the block from the middle, 4 px free to the frame of the orb. Three rows with times are as high as the orb. */
    public static final int EFFECTS_BESIDE_END = 311;
    public static final int EFFECTS_BESIDE_BOTTOM_UP = 1;
    /** In the upper corners of the screen. */
    public static final int EFFECTS_CORNER_MARGIN = 3;
    public static final int EFFECTS_MINIMAP_GAP = 6;
    /** This much of the block may be over the edge of the minimap (which is often round). */
    public static final int EFFECTS_MINIMAP_OVERLAP = 2;
    /** Room for the labels below the minimap, in screen pixels. */
    public static final int MINIMAP_LABELS = 44;
    /** Half the width of vanilla's boss bars with some room, in GUI pixels. */
    public static final int BOSS_BAR_HALF_WIDTH = 94;

    /** The item name starts this far above the top of the cast bar line (text 8 px high, so 6 px stay free). */
    public static final int TEXT_ABOVE_CASTBAR = 14;
    /** Creative: vanilla draws the item name 14 px lower (not the action bar), so the height grows by 14. */
    public static final int CREATIVE_ITEM_NAME_SHIFT = 14;

    /** Vanilla never draws the item name lower than this (reached if the HUD is drawn at half the GUI scale or less). */
    private static final int MIN_TEXT_HEIGHT = 59;
    /** Vanilla draws the action bar this far above {@link #textHeight}. */
    public static final int ACTION_BAR_ABOVE = 13;
    /** Distance of the lines above the action bar (messages of Spell Engine, name of the target). */
    public static final int RAISED_TEXT_PITCH = 12;
    private static final int TEXT_HEIGHT = 8;

    public static Layout of(int width, int height, boolean skillRow, boolean creative) {
        return new Layout(width / 2, height, skillRow, creative, ThemeManager.beltEdges(skillRow), ThemeManager.orbEdges(), crown(skillRow, creative),
                ThemeManager.edges(ThemePart.CASTBAR));
    }

    /**
     * How far the belt reaches above its upper edge: its own crown, and what the graphics in its fixed places have above it (the shield
     * rises above the flat belt anyway). These places never move; only the texts above the belt do.
     */
    private static int crown(boolean skillRow, boolean creative) {
        int belt = skillRow ? BELT_HEIGHT : BELT_HEIGHT_FLAT;
        int crown = ThemeManager.beltEdges(skillRow).up();
        if (skillRow) {
            crown = Math.max(crown, above(ThemePart.SKILL_FRAME, SKILL_UP, belt));
            crown = Math.max(crown, above(ThemePart.SKILL_FRAME_EMPTY, SKILL_UP, belt));
        }
        crown = Math.max(crown, above(skillRow ? ThemePart.XP_DIVIDER_ENGRAVED : ThemePart.XP_DIVIDER_PLAIN, DIVIDER_UP, belt));
        if (skillRow) {
            crown = Math.max(crown, above(ThemePart.XP_DIVIDER_BRONZE, DIVIDER_UP, belt));
        }
        crown = Math.max(crown, above(ThemePart.HOTBAR_SELECTION, SELECTION_UP, belt));
        crown = Math.max(crown, above(ThemePart.HOTBAR_SOCKET_CORNERS, HOTBAR_UP, belt));
        if (!creative) {
            crown = Math.max(crown, above(ThemePart.ARMOR_SHIELD, SHIELD_UP, belt));
            crown = Math.max(crown, above(ThemePart.ARMOR_SHIELD_TOUGH, SHIELD_UP, belt));
            crown = Math.max(crown, above(ThemePart.LEVEL_MEDALLION, skillRow ? MEDALLION_UP : MEDALLION_UP_FLAT, belt));
        }
        return crown;
    }

    /** How far a graphic whose place begins {@code up} pixels above the bottom edge reaches above a belt this high. */
    private static int above(ThemePart part, int up, int belt) {
        return Math.max(0, up + ThemeManager.edges(part).up() - belt);
    }

    // ---- decorations of a theme (phase 16): a crown is drawn behind the cast bar line; only what would be covered moves

    /** Free GUI pixels between the crown of the belt (or of the cast bar) and the item name. */
    public static final int CROWN_TEXT_GAP = 10;
    /**
     * The furthest the things beside the cast bar move outwards for its decorations: on the left the room from the frame of the temperature
     * readout to the place of the left orb frame (cx - 154).
     */
    public static final int MAX_SIDE_SHIFT = 20;

    /**
     * What of the belt canvas is drawn, in coordinates of its box: everything with decorations, else only the box (332 x 67, flat 44); in
     * creative (no orbs) the ends that are otherwise under the orbs are cut off at the width of the box, the crown stays.
     */
    public ThemeDraw.Clip beltClip() {
        ThemeDraw.Clip clip = ThemeManager.decorations() ? ThemeDraw.Clip.NONE : ThemeDraw.Clip.box(BELT_WIDTH, beltHeight());
        return creative ? clip.and(new ThemeDraw.Clip(0, ThemeDraw.Clip.NONE.y0(), BELT_WIDTH, ThemeDraw.Clip.NONE.y1())) : clip;
    }

    /** What of an orb frame canvas is drawn: everything with decorations, else only its 81 x 81 box. */
    public static ThemeDraw.Clip orbClip() {
        return ThemeManager.decorations() ? ThemeDraw.Clip.NONE : ThemeDraw.Clip.box(ORB_UP, ORB_UP);
    }

    /** Top of the orb frames with the crown of the theme, from the bottom edge. */
    public static int orbTopUp() {
        return ORB_UP + ThemeManager.orbEdges().up();
    }

    /** Lower end of the effects above the orbs: one pixel above the frame and its crown, as before at least {@link #EFFECTS_BOTTOM_UP}. */
    public static int effectsBottomUp() {
        return Math.max(EFFECTS_BOTTOM_UP, ORB_UP + ThemeManager.orbEdges().up() + 1);
    }

    /**
     * How far the effects beside the orbs move outwards, away from the decorations at the outer side of the frames: as far as they reach,
     * but only while one pixel stays free at the edge of the screen; the rest may overlap (the effects are in front).
     *
     * @param width screen width in HUD pixels
     * @param end   outer end of the block from the middle without the shift ({@link #EFFECTS_BESIDE_END} with blocks of 72)
     */
    public static int besideShift(int width, int end) {
        return Math.max(0, Math.min(ThemeManager.orbEdges().left(), width / 2 - 1 - end));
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

    /** Left edge of the middle pixel of the left orb. */
    public int leftOrbX() {
        return cx + ORB_LEFT_X;
    }

    /** Left edge of the middle pixel of the right orb. */
    public int rightOrbX() {
        return cx + ORB_RIGHT_X;
    }

    /** Top edge of the middle pixel row of both orbs. */
    public int orbY() {
        return h - ORB_CENTER_UP;
    }

    /** Slot frame of skill {@code slot} (only with the skill row). */
    public int skillX(int slot) {
        return cx + SLOT_X + slot * SLOT_PITCH;
    }

    public int skillY() {
        return h - SKILL_UP;
    }

    public int skillIconX(int slot) {
        return cx + ICON_X + slot * SLOT_PITCH;
    }

    public int skillIconY() {
        return h - SKILL_ICON_UP;
    }

    public int hotbarItemX(int slot) {
        return cx + ICON_X + slot * SLOT_PITCH;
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

    public int offhandItemX() {
        return cx + OFFHAND_ITEM_X;
    }

    public int offhandItemY() {
        return h - OFFHAND_ITEM_UP;
    }

    public int xpX() {
        return cx + XP_X;
    }

    public int xpY() {
        return h - XP_UP;
    }

    public int dividerX() {
        return cx + DIVIDER_X;
    }

    public int dividerY() {
        return h - DIVIDER_UP;
    }

    public int shieldX() {
        return cx + SHIELD_X;
    }

    public int shieldY() {
        return h - SHIELD_UP;
    }

    public int medallionX() {
        return cx + MEDALLION_X;
    }

    public int medallionY() {
        return h - (skillRow ? MEDALLION_UP : MEDALLION_UP_FLAT);
    }

    /** Background of the arrow at place {@code i} (0-3). */
    public int rollX(int i) {
        return cx + ROLL_X + i * ROLL_PITCH;
    }

    public int rollY() {
        return h - (medallionBelow() ? ROLL_UP_FLAT : ROLL_UP);
    }

    /** Left edge of the key for rolling, {@code width} px wide, for this many arrows. */
    public int rollKeyX(int width, int arrows) {
        if (medallionBelow()) {
            return cx + ROLL_X - width;
        }
        int middle = ROLL_X + (ROLL_SIZE + (arrows - 1) * ROLL_PITCH) / 2;
        return cx + Math.max(ROLL_KEY_MIN_X, middle - width / 2);
    }

    public int rollKeyY() {
        return medallionBelow() ? rollY() + (ROLL_SIZE - ROLL_KEY_HEIGHT) / 2 : rollY() + 1 - ROLL_KEY_HEIGHT;
    }

    /** The flat belt with the medallion in its right column (there is none in creative). */
    private boolean medallionBelow() {
        return !skillRow && !creative;
    }

    /** The attack indicator has to leave the right column of the belt. @param rolls the belt shows roll charges */
    private boolean attackAbove(boolean rolls) {
        return rolls || medallionBelow();
    }

    public int attackX(boolean rolls) {
        return cx + (attackAbove(rolls) ? ATTACK_ABOVE_X - artifactShift() : ATTACK_X);
    }

    public int attackY(boolean rolls) {
        return h - (attackAbove(rolls) ? ATTACK_ABOVE_UP - (skillRow ? 0 : FLAT_SHIFT) : ATTACK_UP);
    }

    public int artifactX(int place) {
        return cx + ARTIFACT_X - artifactShift() + place * ARTIFACT_PITCH;
    }

    public int artifactY() {
        return resourceBottom() - ARTIFACT_SIZE;
    }

    /** Places for artifacts. @param attackIndicator the attack indicator of the hotbar is in use; @param rolls the belt shows roll charges */
    public int artifactPlaces(boolean attackIndicator, boolean rolls) {
        return attackIndicator && attackAbove(rolls) ? ARTIFACTS - 1 : ARTIFACTS;
    }

    public int resourceX() {
        return cx + RESOURCE_X + resourceShift();
    }

    /** Lower edge of the icons. */
    public int resourceBottom() {
        return h - (skillRow ? RESOURCE_BOTTOM_UP : RESOURCE_BOTTOM_UP - FLAT_SHIFT);
    }

    /**
     * Where the class resources have to end.
     *
     * @param rolls    roll charges are shown (with the flat belt they are on the same line)
     * @param keyWidth width of the key for rolling
     */
    public int resourceEnd(boolean rolls, int keyWidth) {
        return cx + (rolls && medallionBelow() ? ROLL_X - keyWidth - 2 : RIGHT_COLUMN_END);
    }

    /** Right edge of the temperature readout. */
    public int temperatureRight() {
        return cx + TEMPERATURE_RIGHT - (skillRow ? artifactShift() : 0);
    }

    /** Lower edge of the temperature readout. */
    public int temperatureBottom() {
        return skillRow ? resourceBottom() : h - TEMPERATURE_BOTTOM_UP_FLAT;
    }

    /** Top of the cast bar line, counted from the bottom edge. */
    public int castbarUp() {
        return skillRow ? CASTBAR_UP : CASTBAR_UP - FLAT_SHIFT;
    }

    /**
     * The artifacts left of the cast bar (with the temperature readout on their line and the attack indicator) move outwards by what the
     * frame of the cast bar has beyond its place on the left, at most {@link #MAX_SIDE_SHIFT}; the rest may overlap.
     */
    public int artifactShift() {
        return Mth.clamp(castbar.left(), 0, MAX_SIDE_SHIFT);
    }

    /** The class resources right of the cast bar move outwards the same way. */
    public int resourceShift() {
        return Mth.clamp(castbar.right(), 0, MAX_SIDE_SHIFT);
    }

    public int castbarX() {
        return cx + CASTBAR_X;
    }

    public int castbarY() {
        return h - castbarUp();
    }

    /** Top of a text on the cast bar line in GUI pixels from the bottom edge: in the middle between belt and item name. */
    public int messageUp(HudScale scale) {
        int itemNameBottom = itemNameUp(scale) - TEXT_HEIGHT;
        return (scale.toGui(beltHeight()) + itemNameBottom + TEXT_HEIGHT) / 2;
    }

    /** Top of the first text line above the action bar in GUI pixels from the bottom edge. */
    public int raisedTextUp(HudScale scale) {
        return Math.max(textHeight(scale), MIN_TEXT_HEIGHT) + ACTION_BAR_ABOVE + RAISED_TEXT_PITCH;
    }

    /**
     * Value for {@code Gui.leftHeight/rightHeight} in GUI pixels: vanilla draws the item name at {@code h - max(height, 59)}
     * and the action bar 13 px higher, so both sit above the cast bar line. If the HUD is drawn smaller, its height shrinks,
     * but not the gap: the texts keep the size of the GUI. A crown of the theme higher than the cast bar line lifts them to
     * {@link #CROWN_TEXT_GAP} above it (also with the flat belt and in creative).
     */
    public int textHeight(HudScale scale) {
        return itemNameUp(scale) + (creative ? CREATIVE_ITEM_NAME_SHIFT : 0);
    }

    /** Top of the item name outside creative, in GUI pixels from the bottom edge. */
    private int itemNameUp(HudScale scale) {
        int crowns = Math.max(scale.toGui(beltHeight() + crown), scale.toGui(castbarUp() + castbar.up())) + CROWN_TEXT_GAP;
        return Math.max(scale.toGui(castbarUp()) + TEXT_ABOVE_CASTBAR, crowns);
    }
}
