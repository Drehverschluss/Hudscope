package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.appleskin.AppleSkinSource;
import com.drehverschluss.hudscope.compat.artifacts.ArtifactsSource;
import com.drehverschluss.hudscope.compat.coldsweat.ColdSweatSource;
import com.drehverschluss.hudscope.compat.combatroll.CombatRollSource;
import com.drehverschluss.hudscope.compat.icarus.IcarusSource;
import com.drehverschluss.hudscope.compat.journeymap.JourneyMapSource;
import com.drehverschluss.hudscope.compat.paraglider.ParagliderSource;
import com.drehverschluss.hudscope.compat.raritycore.RarityCoreSource;
import com.drehverschluss.hudscope.compat.runelessrpg.RunelessSource;
import com.drehverschluss.hudscope.compat.spellengine.SpellEngineSource;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.platform.Services;
import com.drehverschluss.hudscope.state.HudState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The sources of the values that do not come from vanilla, and the displays of other mods that Hudscope replaces. Every source
 * starts as its null object ("not there") and is replaced only when its mod is loaded ({@code Services.PLATFORM.isModLoaded}),
 * so a missing mod never loads its classes.
 */
public final class HudSources {
    public static final String SPELL_ENGINE = "spell_engine";
    public static final String PARAGLIDER = "paraglider";
    public static final String ICARUS = "icarus";
    public static final String APPLESKIN = "appleskin";
    public static final String ARTIFACTS = "artifacts";
    public static final String FARMERS_DELIGHT = "farmersdelight";
    public static final String INVENTORY_HUD = "inventoryhud";
    public static final String MIKIS_HUD = "mikis_hud";

    private static volatile ManaSource mana = ManaSource.NONE;
    private static volatile StaminaSource stamina = StaminaSource.NONE;
    private static volatile RollSource roll = RollSource.NONE;
    private static volatile SkillSource skills = SkillSource.NONE;
    private static volatile FoodSource food = FoodSource.NONE;
    private static volatile ArtifactSource artifacts = ArtifactSource.NONE;
    private static volatile MinimapSource minimap = MinimapSource.NONE;
    private static volatile RaritySource rarity = RaritySource.NONE;
    private static volatile TemperatureSource temperature = TemperatureSource.NONE;
    private static volatile ColdSweatSource coldSweat;

    /** HUD layers of other mods whose content Hudscope draws, with the condition for hiding them. */
    private static final Map<ResourceLocation, BooleanSupplier> REPLACED_LAYERS = new HashMap<>();
    private static final List<OwnDisplay> OWN_DISPLAYS = new ArrayList<>();

    private HudSources() {}

    /** Client start: picks the sources for the installed mods. */
    public static void init() {
        List<String> found = new ArrayList<>();
        if (loaded(SPELL_ENGINE, found)) {
            SpellEngineSource source = new SpellEngineSource();
            skills = source;
            replace(SPELL_ENGINE, source.link()::works, "spell_hud");
        }
        if (loaded(RunelessSource.MOD_ID, found)) {
            RunelessSource source = new RunelessSource();
            mana = source;
            if (source.hasDisplayApi()) {
                OWN_DISPLAYS.add(new OwnDisplay(source.link(), source::hideOwnDisplay));
            } else {
                replace(RunelessSource.MOD_ID, source.link()::works, "mana_bar_behind", "mana_bar_front");
            }
        }
        if (loaded(PARAGLIDER, found)) {
            ParagliderSource source = new ParagliderSource();
            stamina = source;
            replace(PARAGLIDER, source.link()::works, "stamina_wheel");
        }
        if (loaded(ICARUS, found)) {
            stamina = first(new IcarusSource(), stamina);
            replace(ICARUS, () -> true, "stamina");
        }
        if (loaded(CombatRollSource.MOD_ID, found)) {
            CombatRollSource source = new CombatRollSource();
            roll = source;
            OWN_DISPLAYS.add(new OwnDisplay(source.link(), source::hideOwnDisplay));
        }
        if (loaded(APPLESKIN, found)) {
            food = new AppleSkinSource();
            replace(APPLESKIN, () -> true, "health_offset", "health_restored", "food_offset", "hunger_restored", "saturation_level", "exhaustion_level");
        }
        if (loaded(ARTIFACTS, found)) {
            ArtifactsSource source = new ArtifactsSource();
            artifacts = source;
            replace(ARTIFACTS, source.link()::works, "artifact_cooldowns");
        }
        if (loaded(ColdSweatSource.MOD_ID, found)) {
            ColdSweatSource source = new ColdSweatSource();
            coldSweat = source;
            temperature = source;
            // body_temp is not replaced here: it is drawn off screen (drawnOffscreen), see there
            replace(ColdSweatSource.MOD_ID, source::active, "vague_temp", "world_temp");
        }
        if (loaded(JourneyMapSource.MOD_ID, found)) {
            minimap = new JourneyMapSource();
        }
        if (loaded(RarityCoreSource.MOD_ID, found)) {
            rarity = new RarityCoreSource();
        }
        // displays at places the Hudscope HUD covers, or that show the same
        if (loaded(FARMERS_DELIGHT, found)) {
            replace(FARMERS_DELIGHT, () -> true, "nourishment", "comfort");
        }
        if (loaded(INVENTORY_HUD, found)) {
            replace(INVENTORY_HUD, () -> true, "potion");
        }
        if (loaded(MIKIS_HUD, found)) {
            replace(MIKIS_HUD, () -> true, "stats");
            Constants.LOG.warn("Hudscope: Miki's Fantasy HUD is installed too. Both replace the same HUD, so Miki's HUD is hidden while the "
                    + "Hudscope HUD is on. Remove one of the two mods, or set hud.enabled to false in config/hudscope/client.json.");
        }
        Constants.LOG.info("Hudscope integrations: {}; right orb: {}, belt: {}", found.isEmpty() ? "none" : String.join(", ", found),
                mana == ManaSource.NONE ? "hunger" : "mana", skills == SkillSource.NONE ? "flat" : "with skill row");
    }

    private static boolean loaded(String mod, List<String> found) {
        boolean loaded = Services.PLATFORM.isModLoaded(mod);
        if (loaded) {
            found.add(mod);
        }
        return loaded;
    }

    private static void replace(String mod, BooleanSupplier condition, String... layers) {
        for (String layer : layers) {
            REPLACED_LAYERS.put(ResourceLocation.fromNamespaceAndPath(mod, layer), condition);
        }
    }

    /** The stamina of {@code a} while it has one to show, else the one of {@code b}. */
    private static StaminaSource first(StaminaSource a, StaminaSource b) {
        return player -> {
            HudState.Stamina value = a.read(player);
            return value.present() ? value : b.read(player);
        };
    }

    /** Every client tick: hides the displays of other mods that are no HUD layers, or gives them back, and reports failed integrations. */
    public static void tick() {
        boolean hudOn = Hud.isOn();
        for (OwnDisplay display : OWN_DISPLAYS) {
            display.update(hudOn);
        }
        Minecraft mc = Minecraft.getInstance();
        String failed;
        while (mc.player != null && (failed = ModLink.nextFailed()) != null) {
            // only in the own chat, nothing is sent
            mc.gui.getChat().addMessage(Component.translatable("message.hudscope.integration.failed", failed).withStyle(ChatFormatting.YELLOW));
        }
    }

    /** A HUD layer of another mod that is not drawn while Hudscope's HUD is active. */
    public static boolean replacesLayer(ResourceLocation id) {
        BooleanSupplier condition = REPLACED_LAYERS.get(id);
        return condition != null && condition.getAsBoolean();
    }

    /**
     * A layer of another mod that keeps state of that mod while it draws, so it is not simply cancelled while Hudscope's HUD is
     * active, but drawn off screen: Cold Sweat smooths the body temperature in {@code cold_sweat:body_temp}, and its frozen hearts,
     * freezing overlay and heat effects on the client use that value.
     */
    public static boolean drawnOffscreen(ResourceLocation id) {
        ColdSweatSource source = coldSweat;
        return source != null && id.equals(COLD_SWEAT_BODY) && source.active();
    }

    /** A layer of another mod that may lie under the HUD and is drawn higher then ({@code hud.TemperatureRenderer#foodLift}). */
    public static boolean liftedLayer(ResourceLocation id) {
        ColdSweatSource source = coldSweat;
        return source != null && id.equals(COLD_SWEAT_FOOD) && source.active();
    }

    private static final ResourceLocation COLD_SWEAT_BODY = ResourceLocation.fromNamespaceAndPath(ColdSweatSource.MOD_ID, "body_temp");
    private static final ResourceLocation COLD_SWEAT_FOOD = ResourceLocation.fromNamespaceAndPath(ColdSweatSource.MOD_ID, "food_effects");

    public static TemperatureSource temperature() {
        return temperature;
    }

    public static ManaSource mana() {
        return mana;
    }

    public static StaminaSource stamina() {
        return stamina;
    }

    public static RollSource roll() {
        return roll;
    }

    public static SkillSource skills() {
        return skills;
    }

    public static FoodSource food() {
        return food;
    }

    public static ArtifactSource artifacts() {
        return artifacts;
    }

    public static MinimapSource minimap() {
        return minimap;
    }

    public static RaritySource rarity() {
        return rarity;
    }

    public static void setMana(ManaSource source) {
        mana = source != null ? source : ManaSource.NONE;
    }

    public static void setStamina(StaminaSource source) {
        stamina = source != null ? source : StaminaSource.NONE;
    }

    public static void setRoll(RollSource source) {
        roll = source != null ? source : RollSource.NONE;
    }

    public static void setSkills(SkillSource source) {
        skills = source != null ? source : SkillSource.NONE;
    }

    public static void setFood(FoodSource source) {
        food = source != null ? source : FoodSource.NONE;
    }
}
