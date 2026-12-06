package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.platform.Services;

/**
 * The sources of the values that do not come from vanilla. Every source starts as its null object ("not there");
 * the integrations of later phases replace it, but only when their mod is loaded
 * ({@code Services.PLATFORM.isModLoaded}), so a missing mod never loads its classes.
 */
public final class HudSources {
    public static final String SPELL_ENGINE = "spell_engine";

    private static volatile ManaSource mana = ManaSource.NONE;
    private static volatile StaminaSource stamina = StaminaSource.NONE;
    private static volatile RollSource roll = RollSource.NONE;
    private static volatile SkillSource skills = SkillSource.NONE;

    private HudSources() {}

    /** Client start: picks the sources for the installed mods. */
    public static void init() {
        // Phase 2: only whether Spell Engine is installed (skill row yes/no), no data yet
        if (Services.PLATFORM.isModLoaded(SPELL_ENGINE)) {
            skills = SkillSource.EMPTY_ROW;
        }
        Constants.LOG.info("Hudscope sources: mana={}, stamina={}, roll={}, skill row={}",
                mana == ManaSource.NONE ? "none (hunger orb)" : "yes", stamina == StaminaSource.NONE ? "none" : "yes",
                roll == RollSource.NONE ? "none" : "yes", skills == SkillSource.NONE ? "no (flat belt)" : "yes");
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
}
