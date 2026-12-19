package com.drehverschluss.hudscope.layout;

import com.drehverschluss.hudscope.theme.ThemeManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Which part of the HUD lies in front of which: every part has a number, a higher one is further in front; parts with the same number keep
 * the order of their default layers ({@link HudPart#defaultLayer}). The number comes from the player ({@link Placement#layer()}), else from
 * the theme ({@code "layers"} in its {@code theme.json}), else it is the default one.
 * <p>
 * A part is always drawn as one group ({@code hud.HudRenderer}); there are no layers within the belt.
 */
public final class HudLayers {
    /** Allowed numbers: -1000 to 1000. */
    public static final int LIMIT = 1000;

    private HudLayers() {}

    /** The layer the part is drawn on. */
    public static int layer(HudPart part) {
        Integer own = HudLayout.placement(part).layer();
        return own != null ? own : layerWithoutPlayer(part);
    }

    /** The layer of the part if the player sets none: the one of the theme, else the default one. */
    public static int layerWithoutPlayer(HudPart part) {
        return ThemeManager.active().layers().getOrDefault(part, part.defaultLayer());
    }

    /** The player or the theme gave the part a layer of its own. */
    public static boolean isSet(HudPart part) {
        return HudLayout.placement(part).layer() != null || ThemeManager.active().layers().containsKey(part);
    }

    /** A part on layer {@code layer} lies in front of another one on layer {@code otherLayer}. */
    public static boolean inFront(HudPart part, int layer, HudPart other, int otherLayer) {
        return layer != otherLayer ? layer > otherLayer : part.defaultLayer() > other.defaultLayer();
    }

    /** {@code part} is drawn after {@code other}. */
    public static boolean inFront(HudPart part, HudPart other) {
        return inFront(part, layer(part), other, layer(other));
    }

    /** All parts in drawing order, the one furthest behind first. */
    public static List<HudPart> order() {
        Map<HudPart, Integer> layers = new EnumMap<>(HudPart.class);
        for (HudPart part : HudPart.values()) {
            layers.put(part, layer(part));
        }
        List<HudPart> parts = new ArrayList<>(layers.keySet());
        parts.sort(Comparator.<HudPart>comparingInt(layers::get).thenComparingInt(HudPart::defaultLayer));
        return parts;
    }

    /**
     * What of a graphic reaches beyond its place ("overhang") is drawn right after the belt, behind everything on it, and the place itself
     * where the part is: while the part hangs on the belt, has no layer of its own and lies in front of the belt. Else the part is drawn in
     * one piece on its layer.
     */
    public static boolean overhangOnBelt(HudPart part) {
        return HudLayout.inBeltGroup(part) && !isSet(part) && inFront(part, HudPart.BELT);
    }

    /** The number as shown to the player, with a real minus sign. */
    public static String show(int layer) {
        return layer < 0 ? "\u2212" + -layer : String.valueOf(layer);
    }

    /**
     * One step of the layout editor: the layer that puts the part just past {@code other}, in front of it or behind it.
     *
     * @return null: that would be beyond {@link #LIMIT}
     */
    public static Integer past(HudPart part, HudPart other, boolean front) {
        int layer = layer(other);
        if (inFront(part, layer, other, layer) != front) {
            layer += front ? 1 : -1;
        }
        return Math.abs(layer) > LIMIT ? null : layer;
    }
}
