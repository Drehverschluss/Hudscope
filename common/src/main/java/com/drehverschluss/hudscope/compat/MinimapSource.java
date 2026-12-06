package com.drehverschluss.hudscope.compat;

/** The area of the minimap on the screen (JourneyMap), so the effects in the corner of the screen can make room. */
@FunctionalInterface
public interface MinimapSource {
    MinimapSource NONE = () -> null;

    /** In screen pixels. */
    record Area(int x, int y, int width, int height) {}

    /** Null: no minimap. Only read while effects are in a corner; must not throw. */
    Area read();
}
