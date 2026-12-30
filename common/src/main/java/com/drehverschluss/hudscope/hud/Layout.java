package com.drehverschluss.hudscope.hud;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.compat.RollSource;
import com.drehverschluss.hudscope.layout.HudLayers;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.HudSizes;
import com.drehverschluss.hudscope.layout.SkillBars;
import com.drehverschluss.hudscope.theme.Graphic;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.drehverschluss.hudscope.theme.ThemePart;
import net.minecraft.util.Mth;

/**
 * All measures of the HUD (layout variant A, measurement list {@code Hudscope-Grafik-Massliste.md}, belt 67 px high since
 * phase 7.6) in HUD pixels (= GUI pixels unless {@link HudScale} draws the HUD smaller), in one place. Reference
 * point: {@code cx} = middle of the belt, {@code h} = its bottom edge; "up" values count from there. In the default layout
 * that is the middle of the screen and its bottom edge. Since phase 21 the belt, the orbs, the shield, the medallion and (since
 * phase 30) the roll charges are placed by the anchor tree of {@link HudLayout} (the player may move them); everything in the belt moves with it. A new
 * {@code Layout} is made every frame, so window size, GUI scale and config changes apply at once.
 * <p>
 * The HUD is 470 wide (cx - 235 to cx + 234). Everything below the skill row is in the same place with and without it.
 *
 * Parts can have sizes ({@link HudLayout#sized()}). What is drawn is still placed as if there were none, here and in the renderers, and
 * {@link HudLayout#in} brings it to its real place. Everything that makes room for the HUD (item name, action bar, messages, chat) needs the
 * real places instead; those methods say so.
 *
 * @param cx       middle of the belt (without sizes)
 * @param h        bottom edge of the belt (without sizes)
 * @param skillRow the belt has the skill row (Spell Engine or Iron's Spells); false: flat belt without it
 * @param creative creative layout: belt only (no orbs, no XP, no armor, no level)
 * @param belt     how far the decorations of the belt of the theme reach beyond its box (none with {@code theme.decorations = false})
 * @param orb      the same for the left orb frame (the right one is its mirror image)
 * @param crown    how far the belt and everything in its fixed places (skill frames, divider, selection, shield, medallion) reach above
 *                 the upper edge of the belt
 * @param castbar  how far the frame of the cast bar reaches beyond its place
 * @param parts    the places of the movable parts
 */
public record Layout(int cx, int h, boolean skillRow, boolean creative, Graphic.Edges belt, Graphic.Edges orb, int crown, Graphic.Edges castbar,
        HudLayout parts) {
    // ---- orbs (orb_frame.png 81 x 81): the centre of an orb is the middle of the pixel (cx - 195, h - 41) on the left and
    // (cx + 194, h - 41) on the right (mirrored around cx). Radii from there to pixel centres: liquid r < 27.5 (diameter
    // 55), glass rim 27.5-29.5, bronze ring 29.5-31.5, groove 31.5-35.5 on the outer half from 55 to 175 degrees, outer
    // edge 35.5-36.5, spikes up to r 39, claws to r 40. The frames cover the ends of the belt by 12 px.
    // Liquid, groove, frame and numbers: hud.orb.OrbRenderer.
    public static final int ORB_LEFT_X = -195;
    public static final int ORB_RIGHT_X = 194;
    public static final int ORB_CENTER_UP = 41;
    /** The middle of an orb in its 81 x 81 box (frame box). */
    public static final int ORB_CENTER = 40;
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
    /** Top of the cooldown number in a skill icon; the key is in the lower right corner, like the count of an item. */
    public static final int COOLDOWN_TEXT_Y = 4;

    // ---- the skill bars 2 and 3 (layout.SkillBars): nine slots like those of the belt, every 25 px across or every 24 px upright. At their
    // default place a bar takes a row of 24 px on the belt, its columns right above those of the skill row.
    public static final int SKILL_BAR_PITCH = SLOT_HEIGHT + 1;
    public static final int SKILL_BAR_LENGTH = (SKILLS - 1) * SLOT_PITCH + SLOT_WIDTH;
    public static final int SKILL_BAR_UPRIGHT = (SKILLS - 1) * SKILL_BAR_PITCH + SLOT_HEIGHT;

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

    // ---- combat roll charges: a place of 40 x 26 in the right column below the medallion, with the key for rolling (Combat Roll's key
    // cap, 12 high) at the top and Combat Roll's arrows (15 x 15, nested into each other, at most 4) below it. Flat belt: the medallion
    // is there, so the place is in the same column above the belt, and the key (while attached) left of the arrows.
    public static final int ROLL_SIZE = 15;
    public static final int ROLL_ARROW_SIZE = 13;
    public static final int ROLL_PITCH = 8;
    public static final int ROLLS = 4;
    public static final int ROLL_KEY_HEIGHT = 12;
    /** The first arrow in the place; the key overlaps the arrows by one pixel. */
    private static final int ROLL_ARROWS_X = 1;
    private static final int ROLL_ARROWS_Y = ROLL_KEY_HEIGHT - 1;
    public static final int ROLLS_WIDTH = ROLL_ARROWS_X + ROLL_SIZE + (ROLLS - 1) * ROLL_PITCH;
    public static final int ROLLS_HEIGHT = ROLL_ARROWS_Y + ROLL_SIZE;
    /** Right edge of the charges and of the class resources. */
    public static final int RIGHT_COLUMN_END = 154;
    public static final int ROLLS_X = RIGHT_COLUMN_END - ROLLS_WIDTH;
    public static final int ROLLS_UP = 35;
    /** Flat belt: the arrows end one pixel above it. */
    public static final int ROLLS_UP_FLAT = BELT_HEIGHT_FLAT + 1 + ROLLS_HEIGHT;

    // ---- attack indicator (vanilla sprites 18 x 18): in the right column, level with the hotbar slots. If the medallion (flat
    // belt) or the place of the roll charges is there: left of the cast bar, between the belt and the item name (third place of the artifacts).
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
    /** Their place next to the cast bar, up to the right column. */
    public static final int RESOURCES_WIDTH = RIGHT_COLUMN_END - RESOURCE_X;
    /** Detached from the cast bar: at most this many, the others go to the effects; the place is wide enough for them with 18 px icons. */
    public static final int RESOURCES_DETACHED = 5;
    public static final int RESOURCES_DETACHED_WIDTH = RESOURCES_DETACHED * (Layout.EFFECT_ICON + 1 + RESOURCE_TEXT_GAP + RESOURCE_TEXT_WIDTH)
            + (RESOURCES_DETACHED - 1) * RESOURCE_GAP;

    // ---- artifacts on cooldown (items 16 x 16): three places left of the cast bar, over the left end of the skill row and right of
    // the shield (which rises above the flat belt). Same lower edge as the class resources.
    public static final int ARTIFACT_X = -116;
    public static final int ARTIFACT_PITCH = 18;
    public static final int ARTIFACTS = 3;
    public static final int ARTIFACT_SIZE = 16;
    /** Their place: three items. */
    public static final int ARTIFACTS_WIDTH = (ARTIFACTS - 1) * ARTIFACT_PITCH + ARTIFACT_SIZE;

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
    private static final int TEXT_SHADOW = 1;

    /** @param scale the screen in HUD pixels */
    public static Layout of(HudScale scale, boolean skillRow, boolean creative) {
        Graphic.Edges castbar = ThemeManager.edges(ThemePart.CASTBAR);
        HudLayout parts = HudLayout.of(scale.width(), scale.height(), scale.hud(), skillRow, creative, sideShift(castbar.left()),
                sideShift(castbar.right()));
        HudLayout.Rect belt = parts.plain(HudPart.BELT);
        Layout l = new Layout(belt.x() + BELT_WIDTH / 2, belt.bottom(), skillRow, creative, ThemeManager.beltEdges(skillRow), ThemeManager.orbEdges(),
                crown(parts, skillRow, creative), castbar, parts);
        return parts.sized() ? l.with(CastLine.clear(l, scale)) : l;
    }

    private Layout with(HudLayout newParts) {
        return new Layout(cx, h, skillRow, creative, belt, orb, crown, castbar, newParts);
    }

    /** The sizes of the parts with what fits on the screen, starting from what is shown now: for the layout editor. */
    public HudSizes sizes(HudScale scale) {
        return HudLayout.sizes(scale.width(), scale.height(), scale.hud(), skillRow, creative, artifactShift(), resourceShift()).from(parts);
    }

    /**
     * How far the belt reaches above its upper edge: its own crown, and what the graphics in its fixed places have above it (the shield
     * rises above the flat belt anyway). Shield and medallion count while they are shown and attached to the belt, where they are; only
     * the texts above the belt move for the crown.
     */
    private static int crown(HudLayout parts, boolean skillRow, boolean creative) {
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
            HudLayout.Rect bottom = parts.plain(HudPart.BELT);
            if (counts(parts, HudPart.SHIELD)) {
                int up = bottom.bottom() - parts.plain(HudPart.SHIELD).y();
                crown = Math.max(crown, above(ThemePart.ARMOR_SHIELD, up, belt));
                crown = Math.max(crown, above(ThemePart.ARMOR_SHIELD_TOUGH, up, belt));
            }
            if (counts(parts, HudPart.MEDALLION)) {
                crown = Math.max(crown, above(ThemePart.LEVEL_MEDALLION, bottom.bottom() - parts.plain(HudPart.MEDALLION).y(), belt));
            }
        }
        return crown;
    }

    /**
     * A part counts for the crown of the belt while it is shown and at its default place on it, in the size of the belt. Moved or with a
     * size of its own, it counts for the texts on its own, if it is where vanilla draws them ({@link #textHeight}).
     */
    private static boolean counts(HudLayout parts, HudPart part) {
        return HudLayout.shown(part) && HudLayout.inBeltGroup(part) && parts.atDefault(part)
                && parts.scale(part) == parts.scale(HudPart.BELT);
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
     * What of the belt canvas is drawn, in coordinates of its box: everything with decorations, else only the box (332 x 67, flat 44). The
     * ends are drawn whole also where no orb lies on them (an orb away from its default place, creative): they show beside it.
     */
    public ThemeDraw.Clip beltClip() {
        return ThemeManager.decorations() ? ThemeDraw.Clip.NONE : ThemeDraw.Clip.box(BELT_WIDTH, beltHeight());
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
        return parts.plain(HudPart.LEFT_ORB).x() + ORB_CENTER;
    }

    /** Top edge of the middle pixel row of the left orb. */
    public int leftOrbY() {
        return parts.plain(HudPart.LEFT_ORB).y() + ORB_CENTER;
    }

    /** Left edge of the middle pixel of the right orb. */
    public int rightOrbX() {
        return parts.plain(HudPart.RIGHT_ORB).x() + ORB_CENTER;
    }

    /** Top edge of the middle pixel row of the right orb. */
    public int rightOrbY() {
        return parts.plain(HudPart.RIGHT_ORB).y() + ORB_CENTER;
    }

    /** The orbs with their decorations lie on each other (moved by the player). */
    public boolean orbsOverlap() {
        return withDecorations(HudPart.LEFT_ORB).overlaps(withDecorations(HudPart.RIGHT_ORB));
    }

    /** The real place of an orb with what its frame has beyond it (the wider side on both, the right frame is mirrored). */
    private HudLayout.Rect withDecorations(HudPart part) {
        int side = Math.max(orb.left(), orb.right());
        HudLayout.Rect r = parts.plain(part);
        return parts.real(part, new HudLayout.Rect(r.x() - side, r.y() - orb.up(), r.w() + 2 * side, r.h() + orb.up() + orb.down()));
    }

    /** Both orbs can be drawn in one go: they do not lie on each other, and have the same size. */
    public boolean orbsTogether() {
        return !orbsOverlap() && parts.samePose(HudPart.LEFT_ORB, HudPart.RIGHT_ORB);
    }

    /** Slot frame of skill {@code slot} (only with the skill row). */
    public int skillX(int slot) {
        return cx + SLOT_X + slot * SLOT_PITCH;
    }

    public int skillY() {
        return h - SKILL_UP;
    }

    /** The skill bar 2 or 3 is drawn: shown and with a skill row on the belt; in the layout editor always (a hidden one faded). */
    public boolean skillBarShown(HudPart bar) {
        return HudLayout.editor() ? SkillBars.available() : SkillBars.shown(bar, skillRow);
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
        return parts.plain(HudPart.SHIELD).x();
    }

    public int shieldY() {
        return parts.plain(HudPart.SHIELD).y();
    }

    /** The shield is drawn (not in creative, not hidden; hidden ones faded in the layout editor). */
    public boolean shieldShown() {
        return !creative && HudLayout.drawn(HudPart.SHIELD);
    }

    /** Its overhang lies behind everything on the belt; detached or with a layer of its own the shield is drawn in one piece. */
    public boolean shieldOnBelt() {
        return HudLayers.overhangOnBelt(HudPart.SHIELD);
    }

    public int medallionX() {
        return parts.plain(HudPart.MEDALLION).x();
    }

    public int medallionY() {
        return parts.plain(HudPart.MEDALLION).y();
    }

    /** The medallion is drawn (not in creative, not hidden; hidden ones faded in the layout editor). */
    public boolean medallionShown() {
        return !creative && HudLayout.drawn(HudPart.MEDALLION);
    }

    /** Its overhang lies behind everything on the belt; detached or with a layer of its own the medallion is drawn in one piece. */
    public boolean medallionOnBelt() {
        return HudLayers.overhangOnBelt(HudPart.MEDALLION);
    }

    /** The roll charges are drawn (not hidden; hidden ones faded in the layout editor). */
    public boolean rollsShown() {
        return HudLayout.drawn(HudPart.ROLL_CHARGES);
    }

    /** Background of the arrow at place {@code i} (0-3). */
    public int rollX(int i) {
        return rolls().x() + ROLL_ARROWS_X + i * ROLL_PITCH;
    }

    public int rollY() {
        return rolls().y() + ROLL_ARROWS_Y;
    }

    /** Right edge of the place of the charges (of four arrows). */
    public int rollsRight() {
        return rolls().right();
    }

    /** The key for rolling is left of the arrows: above the flat belt, while the charges are attached to it. Else it is above them. */
    private boolean rollKeyBeside() {
        return medallionBelow() && HudLayout.inBeltGroup(HudPart.ROLL_CHARGES);
    }

    /** Left edge of the key for rolling, {@code width} px wide, for this many arrows. */
    public int rollKeyX(int width, int arrows) {
        if (rollKeyBeside()) {
            return rollX(0) - width;
        }
        int middle = rollX(0) + (ROLL_SIZE + (arrows - 1) * ROLL_PITCH) / 2;
        return Math.max(rolls().x(), middle - width / 2);
    }

    public int rollKeyY() {
        return rollKeyBeside() ? rollY() + (ROLL_SIZE - ROLL_KEY_HEIGHT) / 2 : rolls().y();
    }

    /** The flat belt with the medallion in its right column (there is none in creative). */
    private boolean medallionBelow() {
        return !skillRow && !creative;
    }

    /**
     * The attack indicator has to leave the right column of the belt: for the medallion of the flat belt, or for the roll charges if their
     * place covers its own there. That depends on the layout, not on the charges the player has right now, so it does not jump.
     *
     * @param rolls there can be roll charges (Combat Roll is installed)
     */
    public boolean attackAbove(boolean rolls) {
        return medallionBelow() || rolls && HudLayout.shown(HudPart.ROLL_CHARGES)
                && parts.place(HudPart.ROLL_CHARGES).overlaps(parts.real(HudPart.BELT,
                        new HudLayout.Rect(cx + ATTACK_X, h - ATTACK_UP, ATTACK_SIZE, ATTACK_SIZE)));
    }

    /** In the right column of the belt; if it has to leave it, on the third place of the artifacts, wherever they are. */
    public int attackX(boolean rolls) {
        return attackAbove(rolls) ? artifacts().x() + ATTACK_ABOVE_X - ARTIFACT_X : cx + ATTACK_X;
    }

    public int attackY(boolean rolls) {
        return attackAbove(rolls) ? artifacts().bottom() + RESOURCE_BOTTOM_UP - ATTACK_ABOVE_UP : h - ATTACK_UP;
    }

    public int artifactX(int place) {
        return artifacts().x() + place * ARTIFACT_PITCH;
    }

    public int artifactY() {
        return artifacts().y();
    }

    /** Places for artifacts. @param attackIndicator the attack indicator of the hotbar is in use; @param rolls Combat Roll is installed */
    public int artifactPlaces(boolean attackIndicator, boolean rolls) {
        return attackIndicator && attackAbove(rolls) ? ARTIFACTS - 1 : ARTIFACTS;
    }

    public boolean artifactsShown() {
        return HudLayout.drawn(HudPart.ARTIFACTS);
    }

    public int resourceX() {
        return resources().x();
    }

    /** Lower edge of the icons. */
    public int resourceBottom() {
        return resources().bottom();
    }

    /**
     * Where the class resources have to end: attached up to the right column of the belt (with the flat belt and roll charges at
     * their default place up to the key for rolling, which is on their line), counted from where they would be without the shift for the cast bar; detached at
     * the end of their place.
     *
     * @param rolls    roll charges are shown
     * @param keyWidth width of the key for rolling
     */
    public int resourceEnd(boolean rolls, int keyWidth) {
        HudLayout.Rect r = resources();
        if (!HudLayout.placement(HudPart.CLASS_RESOURCES).attached()) {
            return r.right();
        }
        int origin = r.x() - resourceShift() - RESOURCE_X;
        boolean key = rollsOnCastbarLine(rolls) && HudLayout.inBeltGroup(HudPart.CLASS_RESOURCES);
        if (key && parts.sized() && !HudLayout.keepsClear(HudPart.CLASS_RESOURCES)) {
            // the key has the size of the roll charges; at their standard place the resources make room for it ({@link CastLine})
            return parts.drawnX(HudPart.CLASS_RESOURCES, parts.realX(HudPart.ROLL_CHARGES, rollX(0) - keyWidth - 2));
        }
        return origin + (key ? ROLLS_X + ROLL_ARROWS_X - keyWidth - 2 : RIGHT_COLUMN_END);
    }

    /** The roll charges stand above the flat belt at their default place. @param rolls there are any */
    boolean rollsOnCastbarLine(boolean rolls) {
        return rolls && medallionBelow() && HudLayout.shown(HudPart.ROLL_CHARGES) && parts.atDefault(HudPart.ROLL_CHARGES);
    }

    /** How many class resources may stand in their place; the others are shown with the effects. */
    public int maxResources() {
        return HudLayout.placement(HudPart.CLASS_RESOURCES).attached() ? Integer.MAX_VALUE : RESOURCES_DETACHED;
    }

    public boolean resourcesShown() {
        return HudLayout.drawn(HudPart.CLASS_RESOURCES);
    }

    /** Right edge of the temperature readout (it grows to the left from there). */
    public int temperatureRight() {
        return temperature().right();
    }

    /** Lower edge of the temperature readout. */
    public int temperatureBottom() {
        return temperature().bottom();
    }

    public boolean temperatureShown() {
        return HudLayout.drawn(HudPart.TEMPERATURE);
    }

    /** Top of the cast bar line, counted from the bottom edge of the belt (its default place), without sizes. */
    public int castbarUp() {
        return skillRow ? CASTBAR_UP : CASTBAR_UP - FLAT_SHIFT;
    }

    /**
     * The artifacts left of the cast bar (with the temperature readout on their line and the attack indicator) move outwards by what the
     * frame of the cast bar has beyond its place on the left, at most {@link #MAX_SIDE_SHIFT}, while they are attached to it; the rest may
     * overlap.
     */
    public int artifactShift() {
        return sideShift(castbar.left());
    }

    /** The class resources right of the cast bar move outwards the same way. */
    public int resourceShift() {
        return sideShift(castbar.right());
    }

    private static int sideShift(int overhang) {
        return Mth.clamp(overhang, 0, MAX_SIDE_SHIFT);
    }

    public int castbarX() {
        return parts.plain(HudPart.CAST_BAR).x();
    }

    public int castbarY() {
        return parts.plain(HudPart.CAST_BAR).y();
    }

    /** The overhang of its frame lies behind everything on the belt; detached or with a layer of its own it is drawn in one piece. */
    public boolean castbarOnBelt() {
        return HudLayers.overhangOnBelt(HudPart.CAST_BAR);
    }

    /** Real middle of the cast bar, HUD pixels. */
    public int castbarMiddle() {
        return parts.realX(HudPart.CAST_BAR, parts.plain(HudPart.CAST_BAR).x() + CASTBAR_WIDTH / 2);
    }

    /** The middle of the messages in GUI pixels: over the cast bar (the middle of the screen in the default layout). */
    public int messageMiddle(HudScale scale, int guiWidth) {
        int middle = castbarMiddle();
        return middle == parts.width() / 2 ? guiWidth / 2 : (int) Math.round(middle * scale.hud() / scale.gui());
    }

    /**
     * A part is on the line of the cast bar (a message there has to leave room for it): shown and level with the cast bar, give or take
     * the height of an item.
     */
    public boolean onCastbarLine(HudPart part) {
        HudLayout.Rect bar = castbarPlace();
        HudLayout.Rect r = parts.place(part);
        return HudLayout.shown(part) && !aboveCastbar(part) && r.bottom() > bar.y() - TEMPERATURE_SIZE && r.y() < bar.bottom() + TEMPERATURE_SIZE;
    }

    /** Something with sizes stands above the cast bar because it has no room beside it ({@link CastLine}). */
    private boolean aboveCastbar(HudPart part) {
        return parts.sized() && parts.place(part).bottom() <= castbarPlace().y();
    }

    /**
     * Top of a text on the cast bar line in GUI pixels from the bottom edge of the screen: in the middle between the upper edge of the belt
     * and the item name of the default layout, counted from the cast bar wherever it is.
     */
    public int messageUp(HudScale scale) {
        double size = parts.scale(HudPart.CAST_BAR);
        int line = scale.toGui(parts.height() - castbarPlace().bottom() - sized(CASTBAR_GAP, size));
        return line + (itemNameUp(scale, size) - scale.toGui(sized(beltHeight(), size))) / 2;
    }

    /** Free pixels between the cast bar and the upper edge of the belt. */
    private static final int CASTBAR_GAP = CASTBAR_UP - CASTBAR_HEIGHT - BELT_HEIGHT;

    /** Top of the first text line above the action bar in GUI pixels from the bottom edge. */
    public int raisedTextUp(HudScale scale) {
        return Math.max(textHeight(scale), MIN_TEXT_HEIGHT) + ACTION_BAR_ABOVE + RAISED_TEXT_PITCH;
    }

    /**
     * Value for {@code Gui.leftHeight/rightHeight} in GUI pixels: vanilla draws the item name at {@code h - max(height, 59)} and the action
     * bar 13 px higher, in the middle of the screen. So they go above every shown part in the band where they are ({@link #BAND} GUI
     * pixels left and right of the middle, lower half of the screen):
     * <ul>
     *     <li>the cast bar: {@link #TEXT_ABOVE_CASTBAR} above it, and a crown of its frame {@link #CROWN_TEXT_GAP} below the name; what
     *     is attached to the cast bar (artifacts, class resources, temperature) is on its line and counts like it;</li>
     *     <li>the skill bars at their default place on the belt; anywhere else they leave the texts where they are;</li>
     *     <li>the belt with its crown (and the shield and medallion at their places), the orbs, a moved shield or medallion, detached parts
     *     and the effect blocks: {@link #CROWN_TEXT_GAP} above their top with the crown;</li>
     *     <li>moved roll charges, only if the texts would lie on them: above their top like the others. Below the crosshair, for example, they
     *     leave the texts where they are.</li>
     * </ul>
     * If the HUD is drawn smaller, its heights shrink, but not the gaps: the texts keep the size of the GUI. Nothing in the band: 0, the
     * vanilla height stays. The default layout gives the same height as before.
     */
    public int textHeight(HudScale scale) {
        int up = bandUp(scale);
        return up < 0 ? 0 : up + (creative ? CREATIVE_ITEM_NAME_SHIFT : 0);
    }

    /** GUI pixels left and right of the middle of the screen where vanilla draws the item name and the action bar. */
    public static final int BAND = 100;

    private int bandUp(HudScale scale) {
        int height = parts.height();
        int middle = parts.width() / 2;
        int half = (int) Math.ceil(BAND * scale.gui() / scale.hud());
        Band band = new Band(scale, height, middle - half, middle + half);
        band.top(parts.place(HudPart.BELT), sized(crown, HudPart.BELT));
        HudLayout.Rect bar = castbarPlace();
        if (band.covers(bar) || lineInBand(band, HudPart.ARTIFACTS) || lineInBand(band, HudPart.CLASS_RESOURCES)
                || lineInBand(band, HudPart.TEMPERATURE)) {
            int up = height - bar.y();
            band.add(Math.max(scale.toGui(up) + TEXT_ABOVE_CASTBAR, scale.toGui(up + sized(castbar.up(), HudPart.CAST_BAR)) + CROWN_TEXT_GAP));
        }
        for (HudPart skills : SkillBars.BARS) {
            if (SkillBars.onBelt(skills, skillRow)) {
                band.top(parts.place(skills), sized(ThemeManager.edges(ThemePart.SKILL_FRAME).up(), skills));
            }
        }
        for (HudPart part : new HudPart[] {HudPart.ARTIFACTS, HudPart.CLASS_RESOURCES, HudPart.TEMPERATURE}) {
            if (HudLayout.shown(part) && (!onCastbar(part) || aboveCastbar(part))) {
                band.top(parts.place(part), 0);
            }
        }
        if (!creative) {
            band.top(parts.place(HudPart.LEFT_ORB), sized(orb.up(), HudPart.LEFT_ORB));
            band.top(parts.place(HudPart.RIGHT_ORB), sized(orb.up(), HudPart.RIGHT_ORB));
            if (shieldShown() && !counts(parts, HudPart.SHIELD)) {
                band.top(parts.place(HudPart.SHIELD), sized(Math.max(ThemeManager.edges(ThemePart.ARMOR_SHIELD).up(),
                        ThemeManager.edges(ThemePart.ARMOR_SHIELD_TOUGH).up()), HudPart.SHIELD));
            }
            if (medallionShown() && !counts(parts, HudPart.MEDALLION)) {
                band.top(parts.place(HudPart.MEDALLION), sized(ThemeManager.edges(ThemePart.LEVEL_MEDALLION).up(), HudPart.MEDALLION));
            }
        }
        for (boolean left : new boolean[] {true, false}) {
            com.drehverschluss.hudscope.hud.effect.EffectBlock block = com.drehverschluss.hudscope.hud.effect.EffectBlock.of(left, scale, this);
            if (block != null) {
                band.top(block.reserved(), 0);
            }
        }
        // last: it depends on where the texts are because of all the others
        if (rollsReserved() && !counts(parts, HudPart.ROLL_CHARGES)) {
            band.avoid(parts.place(HudPart.ROLL_CHARGES), creative ? CREATIVE_ITEM_NAME_SHIFT : 0);
        }
        return band.up;
    }

    /** A part of the cast bar line that hangs on the cast bar (also through the artifacts) lies in the band. */
    private boolean lineInBand(Band band, HudPart part) {
        return HudLayout.shown(part) && onCastbar(part) && band.covers(parts.place(part));
    }

    /** Attached to the cast bar, directly or through the artifacts. */
    private static boolean onCastbar(HudPart part) {
        for (HudPart p = part; p != HudPart.CAST_BAR; p = p.parent()) {
            if (!HudLayout.placement(p).attached()) {
                return false;
            }
        }
        return true;
    }

    /** The highest text height the parts in the band need so far, -1: none. */
    private static final class Band {
        private final HudScale scale;
        private final int height;
        private final int left;
        private final int right;
        private int up = -1;

        private Band(HudScale scale, int height, int left, int right) {
            this.scale = scale;
            this.height = height;
            this.left = left;
            this.right = right;
        }

        boolean covers(HudLayout.Rect r) {
            return r.x() < right && r.right() > left && r.bottom() > height / 2;
        }

        /** The part needs the name {@link #CROWN_TEXT_GAP} above its top and what reaches above its place. */
        void top(HudLayout.Rect r, int crown) {
            if (covers(r)) {
                add(scale.toGui(height - r.y() + crown) + CROWN_TEXT_GAP);
            }
        }

        /**
         * The part only needs the texts above its top if they would lie on it where they are so far.
         *
         * @param shift how much lower than the action bar vanilla draws the item name besides (creative)
         */
        void avoid(HudLayout.Rect r, int shift) {
            if (!covers(r)) {
                return;
            }
            int name = Math.max(up + shift, MIN_TEXT_HEIGHT) - shift;
            boolean below = scale.toGui(height - r.y()) <= name - TEXT_HEIGHT - TEXT_SHADOW;
            boolean above = scale.toGui(height - r.bottom()) >= name + shift + ACTION_BAR_ABOVE;
            if (!below && !above) {
                top(r, 0);
            }
        }

        void add(int textUp) {
            up = Math.max(up, textUp);
        }
    }

    /**
     * Top of the item name of the default layout outside creative with everything in this size, in GUI pixels from the bottom edge of the belt.
     * With skill bars below the cast bar the crown of the belt reaches less far above them.
     */
    private int itemNameUp(HudScale scale, double size) {
        int crowns = Math.max(scale.toGui(sized(beltHeight() + Math.max(0, crown - SkillBars.castBarRaise(skillRow)), size)), scale.toGui(sized(castbarUp() + castbar.up(), size))) + CROWN_TEXT_GAP;
        return Math.max(scale.toGui(sized(castbarUp(), size)) + TEXT_ABOVE_CASTBAR, crowns);
    }

    /** A length in the drawing of the part in real HUD pixels, rounded up. */
    int sized(int length, HudPart part) {
        return sized(length, parts.scale(part));
    }

    private static int sized(int length, double size) {
        return size == 1 ? length : Mth.ceil(length * size - 1e-6);
    }

    // ---- the places of the parts: the real one of the cast bar, the others where they are drawn

    public HudLayout.Rect castbarPlace() {
        return parts.place(HudPart.CAST_BAR);
    }

    private HudLayout.Rect rolls() {
        return parts.plain(HudPart.ROLL_CHARGES);
    }

    /**
     * The texts and the chat have to mind the place of the roll charges where it is moved: Combat Roll is installed and they are not
     * hidden. Also while there are none to show, so nothing jumps when they come and go.
     */
    boolean rollsReserved() {
        return HudSources.roll() != RollSource.NONE && HudLayout.shown(HudPart.ROLL_CHARGES);
    }

    private HudLayout.Rect artifacts() {
        return parts.plain(HudPart.ARTIFACTS);
    }

    private HudLayout.Rect resources() {
        return parts.plain(HudPart.CLASS_RESOURCES);
    }

    private HudLayout.Rect temperature() {
        return parts.plain(HudPart.TEMPERATURE);
    }
}
