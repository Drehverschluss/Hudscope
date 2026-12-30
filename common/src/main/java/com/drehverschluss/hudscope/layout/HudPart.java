package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.hud.Layout;

/**
 * The parts of the HUD that can be moved one by one, in tree order (a parent before its children). Each is attached to a dock point of
 * its parent's place (one of the nine points of {@link HudAnchor}), at the edge it hangs on in the default layout; its default place
 * starts {@link #baseX()}, {@link #baseY()} from there. These are the measures of {@link Layout} (layout variant A), each exactly once:
 * <ul>
 *     <li>the belt: the root, at the middle of the bottom edge of the screen;</li>
 *     <li>the orbs, the shield and the combat roll charges: at the lower edge of the belt (they stay at the bottom when the belt is flat;
 *     the charges then stand above it, {@link HudLayout});</li>
 *     <li>the medallion and the cast bar: at the upper edge of the belt (they move down with the flat belt);</li>
 *     <li>the skill bars 2 and 3 (shown while something is in them, unless the player wants it otherwise): in the middle of the upper edge of the belt, right above its skill
 *     row; where they stand there, and what makes room above them, is in {@link SkillBars};</li>
 *     <li>the artifacts (left) and the class resources (right): at the lower corners of the cast bar, the temperature readout left of
 *     the artifacts;</li>
 *     <li>the two effect blocks: at their orb. Where depends on {@code effects.goodPosition}/{@code badPosition} (above, beside, in the
 *     upper corner); {@code hud.effect.EffectBlock} computes their places, they have none here ({@link #floating()}).</li>
 * </ul>
 * Places are the boxes the HUD reserves (without the overhang of a theme); anchors, offsets and snapping refer to them.
 * <p>
 * Hotbar, offhand, skill row, XP and selection are drawn into the belt picture and only move with the belt.
 */
public enum HudPart implements Movable {
    BELT("belt", null, HudAnchor.BOTTOM_CENTER, 0, 0, Layout.BELT_WIDTH, false),
    LEFT_ORB("leftOrb", BELT, HudAnchor.BOTTOM_LEFT, Layout.ORB_LEFT_X - Layout.ORB_CENTER + Layout.BELT_WIDTH / 2, -Layout.ORB_UP, Layout.ORB_UP, false),
    RIGHT_ORB("rightOrb", BELT, HudAnchor.BOTTOM_RIGHT, Layout.ORB_RIGHT_X - Layout.ORB_CENTER - Layout.BELT_WIDTH / 2, -Layout.ORB_UP, Layout.ORB_UP, false),
    SHIELD("shield", BELT, HudAnchor.BOTTOM_LEFT, Layout.SHIELD_X + Layout.BELT_WIDTH / 2, -Layout.SHIELD_UP, Layout.SHIELD_WIDTH, true),
    MEDALLION("medallion", BELT, HudAnchor.TOP_LEFT, Layout.MEDALLION_X + Layout.BELT_WIDTH / 2, Layout.BELT_HEIGHT - Layout.MEDALLION_UP, Layout.MEDALLION_SIZE, true),
    ROLL_CHARGES("rollCharges", BELT, HudAnchor.BOTTOM_RIGHT, Layout.ROLLS_X - Layout.BELT_WIDTH / 2, -Layout.ROLLS_UP, Layout.ROLLS_WIDTH, true),
    SKILL_BAR_2("skillBar2", BELT, HudAnchor.TOP_CENTER, Layout.SLOT_X, -Layout.SKILL_BAR_PITCH, Layout.SKILL_BAR_LENGTH, true),
    SKILL_BAR_3("skillBar3", BELT, HudAnchor.TOP_CENTER, Layout.SLOT_X, -Layout.SKILL_BAR_PITCH, Layout.SKILL_BAR_LENGTH, true),
    CAST_BAR("castBar", BELT, HudAnchor.TOP_CENTER, Layout.CASTBAR_X, Layout.BELT_HEIGHT - Layout.CASTBAR_UP, Layout.CASTBAR_WIDTH, false),
    ARTIFACTS("artifacts", CAST_BAR, HudAnchor.BOTTOM_LEFT, Layout.ARTIFACT_X - Layout.CASTBAR_X,
            Layout.CASTBAR_UP - Layout.CASTBAR_HEIGHT - Layout.RESOURCE_BOTTOM_UP - Layout.ARTIFACT_SIZE, Layout.ARTIFACTS_WIDTH, true),
    CLASS_RESOURCES("classResources", CAST_BAR, HudAnchor.BOTTOM_RIGHT, Layout.RESOURCE_X - Layout.CASTBAR_X - Layout.CASTBAR_WIDTH,
            Layout.CASTBAR_UP - Layout.CASTBAR_HEIGHT - Layout.RESOURCE_BOTTOM_UP - Layout.RESOURCE_ICON, Layout.RESOURCES_WIDTH, true),
    TEMPERATURE("temperature", ARTIFACTS, HudAnchor.BOTTOM_LEFT, Layout.TEMPERATURE_RIGHT - Layout.ARTIFACT_X - Layout.TEMPERATURE_SIZE,
            -Layout.TEMPERATURE_SIZE, Layout.TEMPERATURE_SIZE, true),
    GOOD_EFFECTS("goodEffects", LEFT_ORB, HudAnchor.TOP_CENTER, 0, 0, 0, true),
    BAD_EFFECTS("badEffects", RIGHT_ORB, HudAnchor.TOP_CENTER, 0, 0, 0, true);

    private final String key;
    private final HudPart parent;
    private final HudAnchor dock;
    private final int baseX;
    private final int baseY;
    private final int width;
    private final boolean hideable;

    HudPart(String key, HudPart parent, HudAnchor dock, int baseX, int baseY, int width, boolean hideable) {
        this.key = key;
        this.parent = parent;
        this.dock = dock;
        this.baseX = baseX;
        this.baseY = baseY;
        this.width = width;
        this.hideable = hideable;
    }

    /** Name in the config ({@code layout.<key>}) and for the editor. */
    public String key() {
        return key;
    }

    /** The part it is attached to; null: the belt (the root, on the screen). */
    public HudPart parent() {
        return parent;
    }

    /** The point of the parent's place it hangs on (for the belt: the screen anchor of the default layout). */
    public HudAnchor dock() {
        return dock;
    }

    /** One of the skill bars 2 and 3. */
    public boolean skillBar() {
        return this == SKILL_BAR_2 || this == SKILL_BAR_3;
    }

    /** The placement of the default layout: at its place and shown; the skill bars 2 and 3 only while something is in them. */
    public Placement standard() {
        return skillBar() ? Placement.DEFAULT.automatic() : Placement.DEFAULT;
    }

    /** From the dock point to the left edge of the default place. */
    public int baseX() {
        return baseX;
    }

    /** From the dock point to the top of the default place. */
    public int baseY() {
        return baseY;
    }

    /** May be hidden ({@link Placement#hidden()}); the belt, the orbs and the cast bar may not. */
    public boolean hideable() {
        return hideable;
    }

    /** Width of the place attached to its parent. */
    public int width() {
        return width;
    }

    /** Width of the place; detached class resources have room for {@link Layout#RESOURCES_DETACHED} of them, an upright skill bar is one slot wide. */
    public int width(Placement p) {
        if (skillBar() && p.vertical()) {
            return Layout.SLOT_WIDTH;
        }
        return width(p.attached());
    }

    private int width(boolean attached) {
        return this == CLASS_RESOURCES && !attached ? Layout.RESOURCES_DETACHED_WIDTH : width;
    }

    /** Height of the place; the belt is lower without the skill row, a skill bar can stand upright. */
    public int height(Placement p, boolean skillRow) {
        return skillBar() && p.vertical() ? Layout.SKILL_BAR_UPRIGHT : height(skillRow);
    }

    private int height(boolean skillRow) {
        return switch (this) {
            case BELT -> skillRow ? Layout.BELT_HEIGHT : Layout.BELT_HEIGHT_FLAT;
            case LEFT_ORB, RIGHT_ORB -> Layout.ORB_UP;
            case SHIELD -> Layout.SHIELD_HEIGHT;
            case MEDALLION -> Layout.MEDALLION_SIZE;
            case ROLL_CHARGES -> Layout.ROLLS_HEIGHT;
            case SKILL_BAR_2, SKILL_BAR_3 -> Layout.SLOT_HEIGHT;
            case CAST_BAR -> Layout.CASTBAR_HEIGHT;
            case ARTIFACTS -> Layout.ARTIFACT_SIZE;
            case CLASS_RESOURCES -> Layout.RESOURCE_ICON;
            case TEMPERATURE -> Layout.TEMPERATURE_SIZE;
            case GOOD_EFFECTS, BAD_EFFECTS -> 0;
        };
    }

    /**
     * The layer of the part where nothing else is set: a higher number is further in front. These are the places in the drawing order the
     * HUD always had, with the belt at 0.
     */
    public int defaultLayer() {
        return switch (this) {
            case BELT -> 0;
            case SKILL_BAR_2 -> 5;
            case SKILL_BAR_3 -> 6;
            case LEFT_ORB -> 10;
            case RIGHT_ORB -> 11;
            case SHIELD -> 20;
            case MEDALLION -> 30;
            case ROLL_CHARGES -> 40;
            case ARTIFACTS -> 50;
            case TEMPERATURE -> 60;
            case CAST_BAR -> 70;
            case CLASS_RESOURCES -> 80;
            case GOOD_EFFECTS -> 90;
            case BAD_EFFECTS -> 100;
        };
    }

    /** Of its width: the point that stays where it is while an attached part grows ({@link Placement#scale()}): the edge or middle it hangs on. */
    public double pivotX() {
        return switch (this) {
            case LEFT_ORB, ARTIFACTS, TEMPERATURE -> 1;
            case RIGHT_ORB, CLASS_RESOURCES -> 0;
            default -> 0.5;
        };
    }

    /** The same for its height: what is in the belt grows from its middle, everything else upwards. */
    public double pivotY() {
        return switch (this) {
            case SHIELD, MEDALLION, ROLL_CHARGES -> 0.5;
            default -> 1;
        };
    }

    /** The effect blocks: their place comes from {@code EffectBlock} (size and place depend on the effect settings), not from the tree. */
    public boolean floating() {
        return this == GOOD_EFFECTS || this == BAD_EFFECTS;
    }

    /** By config name; null if there is none. */
    public static HudPart byKey(String key) {
        for (HudPart part : values()) {
            if (part.key.equals(key)) {
                return part;
            }
        }
        return null;
    }
}
