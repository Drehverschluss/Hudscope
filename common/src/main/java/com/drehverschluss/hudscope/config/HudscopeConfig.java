package com.drehverschluss.hudscope.config;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.layer.LayerPlacement;
import com.drehverschluss.hudscope.layout.HudPart;
import com.drehverschluss.hudscope.layout.Placement;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/**
 * Client config of Hudscope ({@code config/hudscope/client.json}): the keys with their defaults and comments, the
 * values in effect and when they are read again (client start, resource reload with F3+T, {@code /hudscope reload}).
 * Only keys that already work are in the file; later phases add theirs.
 */
public final class HudscopeConfig {
    public static final String HUD_SECTION = "hud";
    public static final ConfigKey.Bool ENABLED = new ConfigKey.Bool(HUD_SECTION, "enabled", true,
            "true: Hudscope replaces the vanilla HUD bars (health, hunger, armor, air, hotbar, XP, effects).",
            "false: the vanilla HUD is drawn as without Hudscope. Takes effect at once after /hudscope reload.");

    public static final String ORBS_SECTION = "orbs";
    public static final ConfigKey.Bool SHOW_NUMBERS = new ConfigKey.Bool(ORBS_SECTION, "showNumbers", true,
            "true: current/maximum value in the middle of both orbs (with \"+N\" below for absorption).",
            "false: no numbers on the orbs.");
    public static final ConfigKey.Num LOW_HEALTH_PULSE = new ConfigKey.Num(ORBS_SECTION, "lowHealthPulse", 0.25, 0.0, 1.0,
            "The health orb pulses calmly while the health is at or below this share of the maximum health",
            "(0.25 = a quarter). 0 turns the pulse off.").slider(0, 1, 0.05, true);
    public static final ConfigKey.Bool DAMAGE_TRAIL = new ConfigKey.Bool(ORBS_SECTION, "damageTrail", true,
            "true: after damage (or spent mana) the lost part of an orb stays bright for a moment and then drains away.",
            "false: the orbs only sink smoothly.");
    public static final ConfigKey.Bool SLOSH = new ConfigKey.Bool(ORBS_SECTION, "slosh", true,
            "true: the liquid in the orbs sloshes when the value changes, leans when you turn quickly and bounces when you jump and land.",
            "false: only the calm waves.");

    public static final String BELT_SECTION = "belt";
    public static final ConfigKey.Int TOUGHNESS_FULL = new ConfigKey.Int(BELT_SECTION, "toughnessFull", 12, 1, 1000,
            "Armor toughness darkens the armor shield from the bottom up. At this armor toughness (and above) the whole",
            "shield is dark (12 = full netherite armor).").slider(1, 40);

    public static final String THEME_SECTION = "theme";
    public static final ConfigKey.ThemeId THEME_DEFAULT = new ConfigKey.ThemeId(THEME_SECTION, "default",
            ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "forge"),
            "The look of the HUD: belt, orb frames, slots and frames, as a theme id. Built in: \"hudscope:forge\" (stone and bronze),",
            "\"hudscope:nether_fortress\", \"hudscope:archwood\", \"hudscope:arcane\", \"hudscope:deepslate_diamond\", \"hudscope:deepslate_ores\",",
            "\"hudscope:geode\", \"hudscope:end\", \"hudscope:vanilla\" (like the windows of the game) and \"hudscope:vanilla_riveted\" (with rivets).",
            "Resource packs can add themes in assets/<namespace>/hudscope_themes/<id>/ (the id is",
            "\"<namespace>:<id>\"). A theme that is not loaded shows hudscope:forge. Changed themes are read again with F3+T.");
    public static final ConfigKey.Bool THEME_BY_DIMENSION = new ConfigKey.Bool(THEME_SECTION, "byDimension", true,
            "true: in a dimension listed in dimensions the HUD shows its theme, elsewhere the default one. false: always the default theme.");
    public static final ConfigKey.ThemeMap THEME_DIMENSIONS = new ConfigKey.ThemeMap(THEME_SECTION, "dimensions",
            pairs("the_nether", "nether_fortress", "the_end", "end"),
            "Theme of a dimension, as pairs \"dimension id\": \"theme id\", e.g. {\"minecraft:the_nether\": \"hudscope:nether_fortress\"}.",
            "Dimensions of other mods work the same way. Unknown dimensions and themes are kept (a theme that is not loaded shows hudscope:forge).");
    public static final ConfigKey.Bool THEME_DECORATIONS = new ConfigKey.Bool(THEME_SECTION, "decorations", true,
            "true: the decorations of a theme around the belt and the orbs (battlements, lanterns) are drawn; the item name, the effects and the",
            "chat move up where a crown needs it. false: everything outside the belt (332 x 67) and the orb frames (81 x 81) is cut off.");
    public static final ConfigKey.Bool THEME_ANIMATIONS = new ConfigKey.Bool(THEME_SECTION, "animations", true,
            "true: moving decorations of a theme move (steam, gears, flickering lanterns), if it has any. false: they stand still; only gauges keep",
            "showing their value.");

    public static final String LAYOUT_SECTION = "layout";
    public static final ConfigKey.PlacementKey LAYOUT_BELT = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.BELT.key(), false,
            "The belt with hotbar, offhand, skill row and XP; everything attached to it moves along.");
    public static final ConfigKey.PlacementKey LAYOUT_LEFT_ORB = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.LEFT_ORB.key(), false,
            "The health orb with its groove. Attached to the lower left corner of the belt.");
    public static final ConfigKey.PlacementKey LAYOUT_RIGHT_ORB = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.RIGHT_ORB.key(), false,
            "The mana (or hunger) orb with its groove. Attached to the lower right corner of the belt.");
    public static final ConfigKey.PlacementKey LAYOUT_SHIELD = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.SHIELD.key(), true,
            "The armor shield. Attached to the lower left corner of the belt.");
    public static final ConfigKey.PlacementKey LAYOUT_MEDALLION = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.MEDALLION.key(), true,
            "The level medallion. Attached to the upper left corner of the belt.");
    public static final ConfigKey.PlacementKey LAYOUT_ROLL_CHARGES = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.ROLL_CHARGES.key(), true,
            "The roll charges of Combat Roll with the key for rolling. Attached to the lower right corner of the belt (above the flat belt).");
    public static final ConfigKey.PlacementKey LAYOUT_SKILL_BAR_2 = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.SKILL_BAR_2,
            "The second skill bar with the spells 10 to 18. Attached to the middle of the upper edge of the belt, right above its skill row; the cast",
            "bar with everything beside it and the item name move up for it there. It is shown while something is in it; {\"hidden\": false} shows it always, {\"hidden\": true} never. \"vertical\": true stands it upright.");
    public static final ConfigKey.PlacementKey LAYOUT_SKILL_BAR_3 = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.SKILL_BAR_3,
            "The third skill bar with the spells 19 to 27, the same. Above the second one if both are at their places.");
    public static final ConfigKey.PlacementKey LAYOUT_CAST_BAR = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.CAST_BAR.key(), false,
            "The cast bar of Spell Engine and Iron's Spells, with the messages of Spell Engine above it. Attached to the middle of the upper edge of the belt.");
    public static final ConfigKey.PlacementKey LAYOUT_ARTIFACTS = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.ARTIFACTS.key(), true,
            "The artifacts on cooldown (and the attack indicator if it has to leave the belt). Attached to the lower left corner of the cast bar.");
    public static final ConfigKey.PlacementKey LAYOUT_CLASS_RESOURCES = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.CLASS_RESOURCES.key(), true,
            "The class resources. Attached to the lower right corner of the cast bar; detached at most 5, the others go to the effects.");
    public static final ConfigKey.PlacementKey LAYOUT_TEMPERATURE = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.TEMPERATURE.key(), true,
            "The temperature readout of Cold Sweat. Attached to the lower left corner of the artifacts (above the shield with the flat belt).");
    public static final ConfigKey.PlacementKey LAYOUT_GOOD_EFFECTS = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.GOOD_EFFECTS.key(), true,
            "The good effects. Attached: where effects.goodPosition puts them, moved by x and y. With an anchor they are free (FREE).");
    public static final ConfigKey.PlacementKey LAYOUT_BAD_EFFECTS = new ConfigKey.PlacementKey(LAYOUT_SECTION, HudPart.BAD_EFFECTS.key(), true,
            "The harmful effects, the same with effects.badPosition.");
    private static final java.util.Map<HudPart, ConfigKey.PlacementKey> PLACEMENTS = java.util.Map.ofEntries(java.util.Map.entry(HudPart.BELT, LAYOUT_BELT),
            java.util.Map.entry(HudPart.LEFT_ORB, LAYOUT_LEFT_ORB), java.util.Map.entry(HudPart.RIGHT_ORB, LAYOUT_RIGHT_ORB),
            java.util.Map.entry(HudPart.SHIELD, LAYOUT_SHIELD), java.util.Map.entry(HudPart.MEDALLION, LAYOUT_MEDALLION),
            java.util.Map.entry(HudPart.ROLL_CHARGES, LAYOUT_ROLL_CHARGES),
            java.util.Map.entry(HudPart.SKILL_BAR_2, LAYOUT_SKILL_BAR_2), java.util.Map.entry(HudPart.SKILL_BAR_3, LAYOUT_SKILL_BAR_3),
            java.util.Map.entry(HudPart.CAST_BAR, LAYOUT_CAST_BAR), java.util.Map.entry(HudPart.ARTIFACTS, LAYOUT_ARTIFACTS),
            java.util.Map.entry(HudPart.CLASS_RESOURCES, LAYOUT_CLASS_RESOURCES), java.util.Map.entry(HudPart.TEMPERATURE, LAYOUT_TEMPERATURE),
            java.util.Map.entry(HudPart.GOOD_EFFECTS, LAYOUT_GOOD_EFFECTS), java.util.Map.entry(HudPart.BAD_EFFECTS, LAYOUT_BAD_EFFECTS));

    public static final String XP_SECTION = "xp";
    public static final ConfigKey.Choice<XpStyle> XP_STYLE = new ConfigKey.Choice<>(XP_SECTION, "style", XpStyle.MEDALLION,
            "MEDALLION: the level medallion shows the progress to the next level, with a thin divider between the skill slots and the hotbar.",
            "BAR: a bar between the skill slots and the hotbar, the medallion only shows the level.");
    public static final ConfigKey.Choice<XpMedallion> XP_MEDALLION = new ConfigKey.Choice<>(XP_SECTION, "medallion", XpMedallion.FILL,
            "Only with style MEDALLION. RING: a ring that closes clockwise from the top. FILL: the middle of the medallion fills from below.");
    public static final ConfigKey.Choice<XpDivider> XP_DIVIDER = new ConfigKey.Choice<>(XP_SECTION, "divider", XpDivider.ENGRAVED,
            "Only with style MEDALLION: the line of the divider. BRONZE: a bright bronze line. ENGRAVED: a dark line cut into the stone.",
            "Without the skill slots there is no line.");

    public static final String SKILLS_SECTION = "skills";
    public static final ConfigKey.Bool SHOW_KEYS = new ConfigKey.Bool(SKILLS_SECTION, "showKeys", true,
            "true: the key of every spell in the lower right corner of its slot.",
            "false: no keys.");
    public static final ConfigKey.Bool SHOW_COOLDOWN_NUMBERS = new ConfigKey.Bool(SKILLS_SECTION, "showCooldownNumbers", true,
            "true: the remaining cooldown in seconds on the slot (from 60 seconds on in minutes, 2M = up to 2 minutes).",
            "false: only the dark veil.");
    public static final ConfigKey.Bool SKILL_BOOK = new ConfigKey.Bool(SKILLS_SECTION, "skillBook", true,
            "true: places and keys of your own for the spells (skills.json), the skill bars 2 and 3, the keys of Hudscope and changing the bar.",
            "false: the spells fill the skill row by themselves and only the keys of their mods work. Everything you set is kept and works again with true.");
    public static final ConfigKey.Choice<KeyMode> KEY_MODE = new ConfigKey.Choice<>(SKILLS_SECTION, "keyMode", KeyMode.SHARED,
            "SHARED: the nine keys of bar 1 belong to the bar in the belt, and the key \"next skill bar\" brings the next bar with something in it into the belt.",
            "PER_BAR: every bar has nine keys of its own, and the bars never change places. The keys are in the controls of the game.");
    public static final ConfigKey.Bool ONE_SPELL = new ConfigKey.Bool(SKILLS_SECTION, "oneSpellAtATime", false,
            "true: while a spell of one mod is being cast, the keys of Hudscope start none of another mod. The keys of the mods themselves are not affected.");

    public static final String EFFECTS_SECTION = "effects";
    public static final ConfigKey.Int MAX_EFFECT_ROWS = new ConfigKey.Int(EFFECTS_SECTION, "maxRows", 3, 1, 8,
            "Rows of status effects per side: 3 effects per row with frames, 4 without. If there are more effects, the last place shows how many more (+N).",
            "Above the orbs there are only as many rows as fit below the subtitle of the game (but at least 2), beside the orbs at",
            "most 3. With frames at most 3 rows everywhere.");
    public static final ConfigKey.Choice<EffectPosition> GOOD_EFFECTS_POSITION = new ConfigKey.Choice<>(EFFECTS_SECTION, "goodPosition",
            EffectPosition.BESIDE_ORB,
            "Where the effects of the left side (good ones) are. ABOVE_ORB: above the health orb. BESIDE_ORB: to the left of it; if the",
            "screen is too narrow, above it. SCREEN_CORNER: in the upper left corner of the screen. FREE: where layout.goodEffects puts",
            "them (the layout editor sets this).");
    public static final ConfigKey.Choice<EffectPosition> BAD_EFFECTS_POSITION = new ConfigKey.Choice<>(EFFECTS_SECTION, "badPosition",
            EffectPosition.BESIDE_ORB,
            "The same for the effects of the right side (harmful ones): above the mana orb, to the right of it, or in the upper right",
            "corner of the screen (beside or below the minimap of JourneyMap if it is there). FREE: where layout.badEffects puts them.");
    public static final ConfigKey.Choice<EffectFrame> EFFECT_FRAME = new ConfigKey.Choice<>(EFFECTS_SECTION, "frame", EffectFrame.COLORED,
            "NONE: only the icons. COLORED: a frame around every effect, green for good, red for harmful and grey for neutral ones.");
    public static final ConfigKey.Choice<EffectTime> EFFECT_TIME = new ConfigKey.Choice<>(EFFECTS_SECTION, "time", EffectTime.BAR,
            "Remaining time. TEXT: as minutes and seconds below the icon. BAR: a small bar that gets shorter. NONE: not shown.",
            "Effects always blink during their last 10 seconds.");
    public static final ConfigKey.Choice<Side> NEUTRAL_EFFECTS_SIDE = new ConfigKey.Choice<>(EFFECTS_SECTION, "neutralEffectsSide", Side.RIGHT,
            "Where neutral effects are shown. RIGHT: with the harmful ones (like vanilla), LEFT: with the good ones.");
    public static final ConfigKey.Bool SHOW_HIDDEN_EFFECTS = new ConfigKey.Bool(EFFECTS_SECTION, "showHiddenEffects", true,
            "true: also shows effects without an icon in the vanilla HUD (showIcon = false, for example from many worn items).",
            "Effects a mod hides from the HUD with its own code stay hidden.");
    public static final ConfigKey.IdList HIDDEN_EFFECTS = new ConfigKey.IdList(EFFECTS_SECTION, "hiddenEffects", List.of(),
            "Effects that are never shown in the HUD, as effect ids, e.g. [\"minecraft:night_vision\"]. Also applies to class resources.");

    public static final String CHAT_SECTION = "chat";
    public static final ConfigKey.Choice<ChatLiftMode> CHAT_LIFT = new ConfigKey.Choice<>(CHAT_SECTION, "lift", ChatLiftMode.AUTO,
            "Draws the chat above the left orb and the effects there (two rows if they are above the orb). AUTO: only if the chat is so",
            "wide that it would cover them, and never with ChatDeck. ALWAYS: at every width. NEVER: the chat stays at its vanilla place.");

    public static final String TEMPERATURE_SECTION = "temperature";
    public static final ConfigKey.Bool TEMPERATURE_ENABLED = new ConfigKey.Bool(TEMPERATURE_SECTION, "enabled", true,
            "Only with Cold Sweat. true: Hudscope shows the body temperature itself and hides Cold Sweat's temperature icons at the",
            "hotbar; its food effects in the corner move above the HUD if they would be under it. false: Cold Sweat's own displays stay.");
    public static final ConfigKey.Choice<OrbEffects> TEMPERATURE_ORB_EFFECTS = new ConfigKey.Choice<>(TEMPERATURE_SECTION, "orbEffects",
            OrbEffects.BOTH,
            "Ice and heat in the glass of the orbs. Cold: rime and ice crystals grow, at the damage threshold the whole glass frosts over.",
            "Heat: a glowing rim, soot and embers grow, the liquid boils, steam rises, at the damage threshold the glass is sooted with",
            "glowing cracks. The frames get frost, icicles, soot and glowing edges. BOTH: both orbs. HEALTH: only the health orb.",
            "OFF: none. Only the health orb shows the frozen health that cannot heal (Cold Sweat's frozen hearts) as a lid of ice at",
            "its top and flashes when the temperature hurts.");
    public static final ConfigKey.Bool TEMPERATURE_BELT_EFFECTS = new ConfigKey.Bool(TEMPERATURE_SECTION, "beltEffects", true,
            "Frost and icicles, or soot, glow and lines of lava creep from the orbs onto the belt; the colder or hotter, the further, until they nearly",
            "meet in the middle. Each half follows its orb (see orbEffects).");
    public static final ConfigKey.Bool TEMPERATURE_INDICATOR = new ConfigKey.Bool(TEMPERATURE_SECTION, "indicator", true,
            "Cold Sweat's body temperature icon at the left end of the line above the belt. With a thermometer also the body",
            "temperature and the temperature around you as numbers. Cold Sweat's switches for its icon, readout and gauge apply.");

    public static final String LAYERS_SECTION = "layers";
    public static final ConfigKey.IdList HIDDEN_LAYERS = new ConfigKey.IdList(LAYERS_SECTION, "hiddenLayers", List.of(),
            "Further HUD layers of other mods that Hudscope hides while its HUD is shown, as layer ids,",
            "e.g. [\"examplemod:stamina_bar\"]. Hudscope lists the ids of all HUD layers",
            "once in the log when the first world is shown; an id that no installed mod registers is reported once.");
    public static final ConfigKey.LayerMap LAYERS = new ConfigKey.LayerMap(LAYERS_SECTION, "layout",
            "HUD layers of the game and other mods that were moved, sized or hidden in the layout editor, by layer id. Only changed ones are listed,",
            "Hudscope leaves the others alone. \"anchor\", \"x\" and \"y\" as in the section layout: the corner, edge or middle of the screen and the GUI",
            "pixels from there. \"scale\" is the size (0.5 to 2) on top of what the mod draws. \"hidden\": true hides the layer. \"from\" is where the mod",
            "draws it, Hudscope measures that itself; without it the layer is measured when it shows up. Layers of missing mods stay in the list.");

    public static final ConfigSpec SPEC = new ConfigSpec("client",
            List.of("Hudscope client config.",
                    "Values that are out of range are set to the nearest allowed value, unknown entries are removed, missing",
                    "ones get their default. If values had to be changed, or the file is not valid JSON, the old file is kept",
                    "as client.json.bak. Read again on /hudscope reload and when the resources are reloaded (F3+T)."),
            List.of(new ConfigSpec.Section(HUD_SECTION, "The HUD itself."),
                    new ConfigSpec.Section(ORBS_SECTION, "The health and mana orbs and their grooves."),
                    new ConfigSpec.Section(BELT_SECTION, "The belt between the orbs."),
                    new ConfigSpec.Section(THEME_SECTION, "The look of the HUD (themes)."),
                    new ConfigSpec.Section(LAYOUT_SECTION, "Where the parts of the HUD are. Empty: the default layout. Only parts that were changed are listed:",
                            "attached to their part with \"x\" and \"y\" as the distance from their default place, e.g. {\"x\": 0, \"y\": -20};",
                            "or detached with \"anchor\" (TOP_LEFT, TOP_CENTER, TOP_RIGHT, CENTER_LEFT, CENTER, CENTER_RIGHT, BOTTOM_LEFT,",
                            "BOTTOM_CENTER, BOTTOM_RIGHT) and \"x\", \"y\" from that edge of the screen, e.g. {\"anchor\": \"BOTTOM_LEFT\", \"x\": 4, \"y\": 0}.",
                            "GUI pixels; positive x moves right, positive y down. \"hidden\": true hides a part that may be hidden.",
                            "\"layer\" says what lies in front: a whole number from -1000 to 1000, a higher one is further in front. Without it: belt 0, skillBar2 5, skillBar3 6,",
                            "leftOrb 10, rightOrb 11, shield 20, medallion 30, rollCharges 40, artifacts 50, temperature 60, castBar 70, classResources 80,",
                            "goodEffects 90, badEffects 100, unless the theme says otherwise. {\"y\": -24, \"layer\": -1}: higher up and behind the belt.",
                            "\"scale\" is the size: 0.5 to 2, without it 1. An attached part also grows with its parent, so the scale of the belt is the one of",
                            "the whole HUD. If the HUD would not fit on the screen, it is shown as large as it fits, and in the wanted size again as soon as",
                            "there is room. \"overflow\": true shows it in the wanted size anyway, then it may stick out. {\"scale\": 1.5}: one and a half times.",
                            "Otherwise a part is always kept on the screen. The layout editor (/hudscope layout) writes this section for you."),
                    new ConfigSpec.Section(XP_SECTION, "The experience: progress to the next level."),
                    new ConfigSpec.Section(SKILLS_SECTION, "The skill slots in the belt (only with Spell Engine or Iron's Spells). Which spell is where, and keys of single spells: skills.json."),
                    new ConfigSpec.Section(EFFECTS_SECTION, "The status effects: good ones left, harmful ones right."),
                    new ConfigSpec.Section(TEMPERATURE_SECTION, "Body temperature (only with Cold Sweat)."),
                    new ConfigSpec.Section(CHAT_SECTION, "The chat."),
                    new ConfigSpec.Section(LAYERS_SECTION, "HUD layers of other mods.")),
            List.of(ENABLED, SHOW_NUMBERS, LOW_HEALTH_PULSE, DAMAGE_TRAIL, SLOSH, TOUGHNESS_FULL, THEME_DEFAULT, THEME_BY_DIMENSION, THEME_DIMENSIONS,
                    THEME_DECORATIONS, THEME_ANIMATIONS, LAYOUT_BELT, LAYOUT_LEFT_ORB, LAYOUT_RIGHT_ORB, LAYOUT_SHIELD, LAYOUT_MEDALLION,
                    LAYOUT_ROLL_CHARGES, LAYOUT_SKILL_BAR_2, LAYOUT_SKILL_BAR_3, LAYOUT_CAST_BAR, LAYOUT_ARTIFACTS, LAYOUT_CLASS_RESOURCES, LAYOUT_TEMPERATURE, LAYOUT_GOOD_EFFECTS, LAYOUT_BAD_EFFECTS, XP_STYLE, XP_MEDALLION, XP_DIVIDER,
                    SKILL_BOOK, KEY_MODE, ONE_SPELL, SHOW_KEYS, SHOW_COOLDOWN_NUMBERS,
                    GOOD_EFFECTS_POSITION, BAD_EFFECTS_POSITION, EFFECT_FRAME, EFFECT_TIME, MAX_EFFECT_ROWS, NEUTRAL_EFFECTS_SIDE, SHOW_HIDDEN_EFFECTS,
                    HIDDEN_EFFECTS, TEMPERATURE_ENABLED, TEMPERATURE_ORB_EFFECTS, TEMPERATURE_BELT_EFFECTS, TEMPERATURE_INDICATOR, CHAT_LIFT, HIDDEN_LAYERS, LAYERS));

    /** Ordered pairs "minecraft:<dimension>" = "hudscope:<theme>" for the default of theme.dimensions. */
    private static java.util.Map<ResourceLocation, ResourceLocation> pairs(String... dimensionAndTheme) {
        java.util.Map<ResourceLocation, ResourceLocation> map = new java.util.LinkedHashMap<>();
        for (int i = 0; i + 1 < dimensionAndTheme.length; i += 2) {
            map.put(ResourceLocation.withDefaultNamespace(dimensionAndTheme[i]), ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, dimensionAndTheme[i + 1]));
        }
        return map;
    }

    private static final JsonConfigFile FILE = new JsonConfigFile(SPEC);
    private static final List<Runnable> CHANGE_LISTENERS = new ArrayList<>();
    private static final List<Runnable> FILE_LISTENERS = new ArrayList<>();
    /** The settings of the player. Only these are ever written, whatever a server sets. */
    private static ConfigValues own = ConfigValues.defaults(SPEC);
    /** What the server the player is on sets; {@link ServerRules#NONE}: nothing. */
    private static ServerRules rules = new ServerRules(java.util.Set.of(), own);
    /** What an operator tries out in the layout editor in place of what the server sets; null: nothing. */
    private static ConfigValues draft;
    /** The values in effect: {@link #own}, over it what the server sets, and in place of that the {@link #draft}. */
    private static volatile ConfigValues values = own;
    /** What the file contains. Differs from the settings of the player only while the config screen is open. */
    private static ConfigValues inFile = own;
    private static int loads;

    private HudscopeConfig() {}

    public static <T> T get(ConfigKey<T> key) {
        return values.get(key);
    }

    public static boolean enabled() {
        return values.get(ENABLED);
    }

    public static boolean showNumbers() {
        return values.get(SHOW_NUMBERS);
    }

    public static double lowHealthPulse() {
        return values.get(LOW_HEALTH_PULSE);
    }

    public static boolean damageTrail() {
        return values.get(DAMAGE_TRAIL);
    }

    public static boolean slosh() {
        return values.get(SLOSH);
    }

    public static int toughnessFull() {
        return values.get(TOUGHNESS_FULL);
    }

    public static boolean themeDecorations() {
        return values.get(THEME_DECORATIONS);
    }

    public static boolean themeAnimations() {
        return values.get(THEME_ANIMATIONS);
    }

    public static XpStyle xpStyle() {
        return values.get(XP_STYLE);
    }

    public static XpMedallion xpMedallion() {
        return values.get(XP_MEDALLION);
    }

    public static XpDivider xpDivider() {
        return values.get(XP_DIVIDER);
    }

    public static boolean showKeys() {
        return values.get(SHOW_KEYS);
    }

    /** Own places and keys for the spells, the skill bars 2 and 3. */
    public static boolean skillBook() {
        return values.get(SKILL_BOOK);
    }

    /** The keys of bar 1 belong to the bar in the belt, and the bars can change places. */
    public static boolean sharedKeys() {
        return values.get(KEY_MODE) == KeyMode.SHARED;
    }

    public static boolean oneSpellAtATime() {
        return values.get(ONE_SPELL);
    }

    public static boolean showCooldownNumbers() {
        return values.get(SHOW_COOLDOWN_NUMBERS);
    }

    public static int maxEffectRows() {
        return values.get(MAX_EFFECT_ROWS);
    }

    /** Where the good effects are: FREE while {@code layout.goodEffects} has an anchor of its own, else the setting (FREE without one: BESIDE_ORB). */
    public static EffectPosition goodEffectsPosition() {
        return effectPosition(values, GOOD_EFFECTS_POSITION, HudPart.GOOD_EFFECTS);
    }

    public static EffectPosition badEffectsPosition() {
        return effectPosition(values, BAD_EFFECTS_POSITION, HudPart.BAD_EFFECTS);
    }

    /** The position the settings {@code v} give for a block: a detached block is FREE, else the option (FREE alone means BESIDE_ORB). */
    public static EffectPosition effectPosition(ConfigValues v, ConfigKey.Choice<EffectPosition> key, HudPart part) {
        if (!v.get(PLACEMENTS.get(part)).attached()) {
            return EffectPosition.FREE;
        }
        EffectPosition position = v.get(key);
        return position == EffectPosition.FREE ? EffectPosition.BESIDE_ORB : position;
    }

    /** The layout key of the block whose position option this is; null for other keys. */
    public static ConfigKey.PlacementKey effectsLayoutKey(ConfigKey<?> positionKey) {
        return positionKey == GOOD_EFFECTS_POSITION ? PLACEMENTS.get(HudPart.GOOD_EFFECTS)
                : positionKey == BAD_EFFECTS_POSITION ? PLACEMENTS.get(HudPart.BAD_EFFECTS) : null;
    }

    public static EffectFrame effectFrame() {
        return values.get(EFFECT_FRAME);
    }

    public static EffectTime effectTime() {
        return values.get(EFFECT_TIME);
    }

    public static Side neutralEffectsSide() {
        return values.get(NEUTRAL_EFFECTS_SIDE);
    }

    public static boolean showHiddenEffects() {
        return values.get(SHOW_HIDDEN_EFFECTS);
    }

    public static List<ResourceLocation> hiddenEffects() {
        return values.get(HIDDEN_EFFECTS);
    }

    public static boolean temperatureEnabled() {
        return values.get(TEMPERATURE_ENABLED);
    }

    /** Which orbs show the temperature; OFF while the whole integration is off. */
    public static OrbEffects temperatureOrbEffects() {
        return values.get(TEMPERATURE_ENABLED) ? values.get(TEMPERATURE_ORB_EFFECTS) : OrbEffects.OFF;
    }

    public static boolean temperatureBeltEffects() {
        return values.get(TEMPERATURE_ENABLED) && values.get(TEMPERATURE_BELT_EFFECTS);
    }

    public static boolean temperatureIndicator() {
        return values.get(TEMPERATURE_ENABLED) && values.get(TEMPERATURE_INDICATOR);
    }

    public static ChatLiftMode chatLift() {
        return values.get(CHAT_LIFT);
    }

    /** Where the player put this part of the HUD ({@link Placement#DEFAULT}: the default layout). */
    public static Placement placement(HudPart part) {
        return values.get(PLACEMENTS.get(part));
    }

    /** The config key of the place of this part. */
    public static ConfigKey.PlacementKey placementKey(HudPart part) {
        return PLACEMENTS.get(part);
    }

    /** The position option of an effect block; null for the other parts. */
    public static ConfigKey.Choice<EffectPosition> effectsPositionKey(HudPart part) {
        return part == HudPart.GOOD_EFFECTS ? GOOD_EFFECTS_POSITION : part == HudPart.BAD_EFFECTS ? BAD_EFFECTS_POSITION : null;
    }

    /** Every key of the own parts the layout editor changes: their places and the position options of the effect blocks. */
    public static List<ConfigKey<?>> layoutKeys() {
        List<ConfigKey<?>> keys = new ArrayList<>();
        for (HudPart part : HudPart.values()) {
            keys.add(PLACEMENTS.get(part));
        }
        keys.add(GOOD_EFFECTS_POSITION);
        keys.add(BAD_EFFECTS_POSITION);
        return keys;
    }

    public static List<ResourceLocation> hiddenLayers() {
        return values.get(HIDDEN_LAYERS);
    }

    /** What the player changed about a HUD layer of the game or another mod; {@link LayerPlacement#NONE}: nothing. */
    public static LayerPlacement layer(ResourceLocation id) {
        return values.get(LAYERS).getOrDefault(id, LayerPlacement.NONE);
    }

    /** The values with this change of a layer; {@link LayerPlacement#NONE} takes it out of the list. */
    public static ConfigValues withLayer(ConfigValues v, ResourceLocation id, LayerPlacement placement) {
        java.util.Map<ResourceLocation, LayerPlacement> layers = new java.util.LinkedHashMap<>(v.get(LAYERS));
        if (placement.isNone()) {
            layers.remove(id);
        } else {
            layers.put(id, placement);
        }
        return v.with(LAYERS, java.util.Collections.unmodifiableMap(layers));
    }

    /** All values in effect. */
    public static ConfigValues values() {
        return values;
    }

    /** How often the file was read. */
    public static int loads() {
        return loads;
    }

    /** Called whenever the values in effect may have changed, also for changes in the config screen that are not saved yet. */
    public static synchronized void onChange(Runnable listener) {
        CHANGE_LISTENERS.add(listener);
    }

    /** Called after every load and after the config screen saved changes. */
    public static synchronized void onLoad(Runnable listener) {
        FILE_LISTENERS.add(listener);
    }

    /** Places of the skill bars that can be hidden. */
    static List<ConfigKey.PlacementKey> skillBarKeys() {
        return List.of(LAYOUT_SKILL_BAR_2, LAYOUT_SKILL_BAR_3);
    }

    /**
     * Config screen: uses these values at once, without writing the file. What the server sets does not change; in the draft of an operator it
     * does, and only there.
     */
    public static synchronized void preview(ConfigValues next) {
        ConfigValues mine = next;
        for (HudArea area : rules.locked()) {
            mine = mine.take(own, area.keys());
        }
        if (rules.locks(HudArea.LAYOUT) && draft == null) {
            // whether a skill bar is shown stays with the player
            for (ConfigKey.PlacementKey bar : skillBarKeys()) {
                mine = mine.with(bar, own.get(bar).visibleLike(next.get(bar)));
            }
        }
        own = mine;
        if (draft != null) {
            draft = next;
        }
        refresh();
    }

    // ------------------------------------------------------------------------------------------------ what a server sets

    /** The settings of the player, also those a server covers right now. */
    public static ConfigValues own() {
        return own;
    }

    /** What the server sets right now. */
    public static ServerRules rules() {
        return rules;
    }

    /** The server sets this area. Also true for an operator who has a draft. */
    public static boolean locked(HudArea area) {
        return rules.locks(area);
    }

    /** The player cannot change this setting here, the server sets it. */
    public static boolean fixed(ConfigKey<?> key) {
        return draft == null && rules.locks(HudArea.of(key));
    }

    /** These values without the changes to what the player cannot change here. */
    public static ConfigValues allowed(ConfigValues next) {
        ConfigValues result = next;
        if (draft == null) {
            for (HudArea area : rules.locked()) {
                result = result.take(values, area.keys());
            }
        }
        return result;
    }

    /** From now on this server sets that; {@link ServerRules#NONE} on the way out. */
    public static synchronized void rules(ServerRules next) {
        if (next.locked().isEmpty() && rules.locked().isEmpty()) {
            return;
        }
        if (next.locked().isEmpty()) {
            draft = null;
        } else if (draft != null) {
            // a changed draft goes on; one that is not follows the server, and so does what the server sets only from now on
            boolean changed = draftChanged();
            for (HudArea area : next.locked()) {
                if (!changed || !rules.locks(area)) {
                    draft = draft.take(next.values(), area.keys());
                }
            }
        }
        rules = next;
        refresh();
    }

    /** An operator tries something out: from now on {@link #preview} changes only what this player sees. It starts with what the server sets. */
    public static synchronized void startDraft() {
        if (draft == null && !rules.locked().isEmpty()) {
            draft = values;
            refresh();
        }
    }

    /** The draft is gone, what the server sets is in effect again. */
    public static synchronized void endDraft() {
        if (draft != null) {
            draft = null;
            refresh();
        }
    }

    /** There is something in the draft that the server does not set like that, so it would be lost without giving it to the server. */
    public static synchronized boolean draftChanged() {
        if (draft == null) {
            return false;
        }
        // the way the server would have it: numbers rounded, and without what stays with the player
        ServerRules sent = ServerRules.fromBytes(rules.adopt(rules.locked(), draft).toBytes(), ServerRules.MOST_FROM_SERVER, new ArrayList<>());
        return sent == null || rules.locked().stream().flatMap(area -> area.keys().stream())
                .anyMatch(key -> !sent.values().get(key).equals(rules.values().get(key)));
    }

    public static boolean drafting() {
        return draft != null;
    }

    /** What an operator gives the server: the draft, or without one the own settings. */
    public static synchronized ConfigValues forServer() {
        return draft != null ? values : own;
    }

    /** The settings of the player and the draft at one moment, to go back to. */
    public record Snapshot(ConfigValues own, ConfigValues draft) {}

    public static synchronized Snapshot snapshot() {
        return new Snapshot(own, draft);
    }

    /** Back to that moment. What the server set in the meantime stays. */
    public static synchronized void restore(Snapshot then) {
        own = then.own;
        if (draft != null && then.draft != null) {
            draft = then.draft;
        }
        refresh();
    }

    /** These settings of the player as they were at that moment, the others as they are. */
    public static synchronized void restoreOwn(Snapshot then, List<ConfigKey<?>> keys) {
        own = own.take(then.own, keys);
        refresh();
    }

    /**
     * Hudscope found out where a layer comes from that was moved before anybody saw it. That belongs to the one who moved it: the player, the
     * server or the draft.
     *
     * @return the settings of the player changed and have to be saved
     */
    public static synchronized boolean settle(ResourceLocation id, LayerPlacement placement) {
        boolean server = rules.locks(HudArea.DISPLAYS);
        if (!server) {
            own = withLayer(own, id, placement);
        } else {
            rules = new ServerRules(rules.locked(), withLayer(rules.values(), id, placement));
        }
        if (draft != null) {
            draft = withLayer(draft, id, placement);
        }
        refresh();
        return !server;
    }

    private static void refresh() {
        values = overlay();
        CHANGE_LISTENERS.forEach(Runnable::run);
    }

    private static ConfigValues overlay() {
        ConfigValues result = own;
        for (HudArea area : rules.locked()) {
            result = result.take(draft != null ? draft : rules.values(), area.keys());
        }
        if (rules.locks(HudArea.LAYOUT)) {
            for (ConfigKey.PlacementKey bar : skillBarKeys()) {
                result = result.with(bar, result.get(bar).visibleLike(own.get(bar)));
            }
        }
        return result;
    }

    // ------------------------------------------------------------------------------------------------ the file

    /**
     * Config screen: writes the settings of the player, if they differ from the file.
     *
     * @return false: the file could not be written, the values stay in effect until the game is closed
     */
    public static synchronized boolean save() {
        List<String> changes = own.changesFrom(inFile);
        if (changes.isEmpty()) {
            return true;
        }
        if (!FILE.save(own)) {
            return false;
        }
        inFile = own;
        Constants.LOG.info("Hudscope config {}: saved, changed: {}", SPEC.displayPath(), String.join(", ", changes));
        FILE_LISTENERS.forEach(Runnable::run);
        return true;
    }

    /**
     * Reads the file (client start, resource reload, {@code /hudscope reload}) and logs what changed.
     *
     * @return what happened, for the message of the command
     */
    public static synchronized JsonConfigFile.Result load() {
        ConfigValues before = own;
        JsonConfigFile.Result result = FILE.load();
        own = result.values();
        inFile = own;
        values = overlay();
        if (loads > 0) {
            List<String> changes = own.changesFrom(before);
            if (!changes.isEmpty()) {
                Constants.LOG.info("Hudscope config {}: reloaded, changed: {}", SPEC.displayPath(), String.join(", ", changes));
            }
        } else {
            Constants.LOG.info("Hudscope config {}: loaded, HUD {}", SPEC.displayPath(), enabled() ? "on" : "off (vanilla HUD)");
        }
        loads++;
        CHANGE_LISTENERS.forEach(Runnable::run);
        FILE_LISTENERS.forEach(Runnable::run);
        return result;
    }
}
