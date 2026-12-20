package com.drehverschluss.hudscope.theme;

import com.drehverschluss.hudscope.layout.HudPart;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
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
 * @param layers     what lies in front of what ({@code "layers"}, see {@code HudLayers}): only the entries of this theme, never of its fallback
 * @param overhangFront graphics whose overhang is drawn in front of the skill frames ({@code "overhangFront"} of the theme each picture comes from)
 * @param animations what moves on the canvases above and the dividers ({@code "animations"}), from the same theme as their picture, in drawing order
 * @param rightAnimations what moves on {@code rightFrame}
 * @param frameCells opaque GUI pixels of the orb frame; null: no frame
 * @param rightFrameCells the same of {@code rightFrame}
 * @param clocks     the clocks its animations run on ({@code hud.AnimationClocks})
 * @param showsValues some animation shows a value of the game
 */
public record Theme(ResourceLocation id, String name, String author, Map<ThemePart, Graphic> parts, Map<ThemePart, Graphic> overlays,
        Graphic rightFrame, Map<ThemePart, Graphic> rightOverlays, float grooveFrom, float grooveTo, ThemeColors colors, Map<HudPart, Integer> layers,
        Set<ThemePart> overhangFront, Map<ThemePart, List<ThemeAnimation>> animations, List<ThemeAnimation> rightAnimations,
        Cells frameCells, Cells rightFrameCells, Set<ThemeAnimation.Clock> clocks, boolean showsValues) {
    /** Groove of the theme "Forge" (0.2.0): from 55 to 175 degrees. */
    public static final float FORGE_GROOVE_FROM = 55f;
    public static final float FORGE_GROOVE_TO = 175f;

    public Theme {
        parts = Map.copyOf(parts);
        overlays = Map.copyOf(overlays);
        rightOverlays = Map.copyOf(rightOverlays);
        layers = Map.copyOf(layers);
        overhangFront = Set.copyOf(overhangFront);
        animations = Map.copyOf(animations);
        rightAnimations = List.copyOf(rightAnimations);
        clocks = Set.copyOf(clocks);
    }

    /** The clocks of all these animations, and whether any of them shows a value. */
    Theme(ResourceLocation id, String name, String author, Map<ThemePart, Graphic> parts, Map<ThemePart, Graphic> overlays, Graphic rightFrame,
            Map<ThemePart, Graphic> rightOverlays, float grooveFrom, float grooveTo, ThemeColors colors, Map<HudPart, Integer> layers,
            Set<ThemePart> overhangFront, Map<ThemePart, List<ThemeAnimation>> animations, List<ThemeAnimation> rightAnimations, Cells frameCells,
            Cells rightFrameCells) {
        this(id, name, author, parts, overlays, rightFrame, rightOverlays, grooveFrom, grooveTo, colors, layers, overhangFront, animations, rightAnimations,
                frameCells, rightFrameCells, all(animations, rightAnimations).map(ThemeAnimation::clock).filter(Objects::nonNull).collect(Collectors.toSet()),
                all(animations, rightAnimations).anyMatch(a -> a.value() != null));
    }

    private static Stream<ThemeAnimation> all(Map<ThemePart, List<ThemeAnimation>> animations, List<ThemeAnimation> right) {
        return Stream.concat(animations.values().stream().flatMap(List::stream), right.stream());
    }

    public Graphic part(ThemePart part) {
        return parts.get(part);
    }

    public Graphic overlay(ThemePart part, boolean right) {
        return right && rightFrame != null ? rightOverlays.get(part) : overlays.get(part);
    }

    /** What moves on a canvas or a divider; for the right orb without a frame of its own the same as for the left one (then drawn mirrored with it). */
    public List<ThemeAnimation> animations(ThemePart canvas, boolean right) {
        return right && rightFrame != null ? rightAnimations : animations.getOrDefault(canvas, List.of());
    }

    /** What this graphic has beyond its place is drawn in front of the skill frames instead of right after the belt. */
    public boolean overhangInFront(ThemePart part) {
        return overhangFront.contains(part);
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
