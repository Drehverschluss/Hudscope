package com.drehverschluss.hudscope.config;

/** Which orbs show the body temperature of Cold Sweat ({@code temperature.orbEffects}). */
public enum OrbEffects {
    /** Both orbs; the ice lid and the flash only in the health orb. */
    BOTH,
    /** Only the health orb. */
    HEALTH,
    OFF;

    public boolean health() {
        return this != OFF;
    }

    public boolean right() {
        return this == BOTH;
    }
}
