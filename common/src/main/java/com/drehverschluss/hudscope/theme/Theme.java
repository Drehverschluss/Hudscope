package com.drehverschluss.hudscope.theme;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * A theme as loaded and checked by {@link ThemeManager}: for every part the graphic to draw (its own one or the one of its fallback
 * theme), the overlays that belong to the canvases it draws, the groove of its orb frame and its colours.
 *
 * @param id         {@code <namespace>:<folder>}
 * @param name       shown in the config screen (English, as in the original)
 * @param author     who designed it
 * @param parts      every part that is not an overlay; a part is missing only if even "Forge" lacks it
 * @param overlays   overlays of the canvases above, from the same theme as their canvas; missing ones are not drawn
 * @param rightFrame the right orb frame as a file of its own, null: the left one mirrored
 * @param rightOverlays overlays of {@code rightFrame} (keyed like the left ones)
 * @param grooveFrom start of the groove fill in degrees (0 = bottom, 180 = top), of the theme of the orb frame
 * @param grooveTo   end of the groove fill
 * @param colors     colours of the look
 */
public record Theme(ResourceLocation id, String name, String author, Map<ThemePart, Graphic> parts, Map<ThemePart, Graphic> overlays,
        Graphic rightFrame, Map<ThemePart, Graphic> rightOverlays, float grooveFrom, float grooveTo, ThemeColors colors) {
    /** Groove of the theme "Forge" (0.2.0): from 55 to 175 degrees. */
    public static final float FORGE_GROOVE_FROM = 55f;
    public static final float FORGE_GROOVE_TO = 175f;

    public Theme {
        parts = Map.copyOf(parts);
        overlays = Map.copyOf(overlays);
        rightOverlays = Map.copyOf(rightOverlays);
    }

    public Graphic part(ThemePart part) {
        return parts.get(part);
    }

    public Graphic overlay(ThemePart part, boolean right) {
        return right && rightFrame != null ? rightOverlays.get(part) : overlays.get(part);
    }

    /** A graphic other than belt and orb frame is larger than its place. */
    public boolean oversized() {
        for (Map.Entry<ThemePart, Graphic> e : parts.entrySet()) {
            if (e.getKey().kind() == ThemePart.Kind.PART && e.getValue().oversized()) {
                return true;
            }
        }
        return false;
    }

    /** How far the opaque pixels of a graphic reach beyond its place; {@link Graphic.Edges#NONE} if it is missing. */
    public Graphic.Edges edges(ThemePart part) {
        Graphic g = parts.get(part);
        return g != null ? g.edges() : Graphic.Edges.NONE;
    }
}
