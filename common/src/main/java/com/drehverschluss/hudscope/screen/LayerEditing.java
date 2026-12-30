package com.drehverschluss.hudscope.screen;

import com.drehverschluss.hudscope.config.ConfigValues;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.layer.LayerBox;
import com.drehverschluss.hudscope.layer.LayerPart;
import com.drehverschluss.hudscope.layer.LayerPlacement;
import com.drehverschluss.hudscope.layer.LayerRules;
import com.drehverschluss.hudscope.layer.LayerSpot;
import com.drehverschluss.hudscope.layer.LayerSpots;
import com.drehverschluss.hudscope.layer.LayerWatch;
import com.drehverschluss.hudscope.layout.HudAnchor;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.layout.Placement;
import com.mojang.blaze3d.platform.Window;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The layers of the game and other mods in the layout editor: which ones it shows, where they are and what a change makes of the config. All
 * places in GUI pixels; the editor turns them into those of the HUD.
 */
final class LayerEditing {
    /** Ticked in the list, until the game is closed. The changed ones are always shown. */
    private static final Set<ResourceLocation> CHOSEN = new LinkedHashSet<>();

    private LayerEditing() {}

    static boolean chosen(ResourceLocation id) {
        return CHOSEN.contains(id);
    }

    static void choose(ResourceLocation id, boolean show) {
        if (show) {
            CHOSEN.add(id);
        } else {
            CHOSEN.remove(id);
        }
    }

    /** The layers with a frame in the editor. */
    static List<LayerPart> parts() {
        return LayerRules.movable().stream().filter(LayerEditing::shown).map(LayerPart::new).toList();
    }

    static boolean shown(ResourceLocation id) {
        return CHOSEN.contains(id) || LayerRules.changed(id);
    }

    /** It draws nothing in this moment. */
    static boolean absent(LayerPart part) {
        return !LayerSpots.visible(part.id()) || LayerRules.hidden(part.id());
    }

    /** One that is not there: how it looked when it was seen last. @return false: nobody knows */
    static boolean drawLast(GuiGraphics g, LayerPart part, double solid) {
        return LayerSpots.draw(g, part.id(), box(part), width(), height(), solid);
    }

    static int width() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    static int height() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    static boolean seen(LayerPart part) {
        return LayerSpots.spot(part.id()) != null;
    }

    private static LayerSpot spot(LayerPart part) {
        LayerSpot spot = LayerSpots.spot(part.id());
        return spot != null ? spot : LayerSpot.UNSEEN;
    }

    static LayerPlacement placement(LayerPart part) {
        return HudscopeConfig.layer(part.id());
    }

    /** Where it is, or would be if it were there. */
    static LayerBox box(LayerPart part) {
        LayerPlacement p = placement(part);
        if (!seen(part) && p.moved()) {
            // its place is known, only not its size
            return new LayerPlacement(p.anchor(), p.x(), p.y(), p.scale(), p.hidden(), null).placed(LayerSpot.UNSEEN, width(), height());
        }
        double[] in = LayerSpots.visible(part.id()) ? LayerWatch.keptIn(part.id()) : new double[2];
        return p.placed(spot(part), width(), height()).moved(in[0], in[1]);
    }

    /** Where its mod draws it, in the size it has now. */
    static LayerBox home(LayerPart part) {
        return placement(part).home(spot(part), true, width(), height()).placed(spot(part), width(), height());
    }

    /** The corner, edge or middle it is anchored at; before it was moved the one it would get. */
    static HudAnchor anchor(LayerPart part) {
        LayerPlacement p = placement(part);
        if (p.moved()) {
            return p.anchor();
        }
        LayerBox b = box(part);
        return HudAnchor.nearest(Mth.floor((b.left() + b.right()) / 2), Mth.floor((b.top() + b.bottom()) / 2), width(), height());
    }

    static ConfigValues with(LayerPart part, LayerPlacement p) {
        return HudscopeConfig.withLayer(HudscopeConfig.values(), part.id(), p);
    }

    /** With its upper left corner here, kept on the screen. */
    static ConfigValues moved(LayerPart part, double left, double top) {
        LayerBox b = box(part);
        double x = Mth.clamp(left, 0, Math.max(0, width() - b.width()));
        double y = Mth.clamp(top, 0, Math.max(0, height() - b.height()));
        LayerSpot spot = spot(part);
        return with(part, placement(part).at(spot, seen(part), x, y, width(), height()).tidy(spot, width(), height()));
    }

    /** Back where its mod draws it; its size and hidden stay. */
    static ConfigValues atHome(LayerPart part) {
        return with(part, placement(part).home(spot(part), seen(part), width(), height()));
    }

    static ConfigValues sized(LayerPart part, double size) {
        LayerSpot spot = spot(part);
        return with(part, placement(part).sized(spot, seen(part), size, width(), height()).tidy(spot, width(), height()));
    }

    /** Sizes with whole screen pixels per GUI pixel. */
    static List<Double> sharp() {
        Window window = Minecraft.getInstance().getWindow();
        List<Double> sizes = new ArrayList<>();
        for (int pixels = 1; pixels <= window.getGuiScale() * Placement.MAX_SCALE; pixels++) {
            double size = pixels / window.getGuiScale();
            if (size >= Placement.MIN_SCALE) {
                sizes.add(size);
            }
        }
        return sizes;
    }

    /** Shown again also takes it out of the list {@code hiddenLayers}. */
    static ConfigValues hidden(LayerPart part, boolean hide) {
        ConfigValues next = with(part, placement(part).hidden(hide));
        return hide ? next : listed(next, part);
    }

    /** As its mod draws it, and shown. */
    static ConfigValues reset(LayerPart part) {
        return listed(with(part, LayerPlacement.NONE), part);
    }

    private static ConfigValues listed(ConfigValues values, LayerPart part) {
        List<ResourceLocation> ids = values.get(HudscopeConfig.HIDDEN_LAYERS);
        return ids.contains(part.id()) ? values.with(HudscopeConfig.HIDDEN_LAYERS, ids.stream().filter(id -> !id.equals(part.id())).toList()) : values;
    }

    /** As HUD pixels. */
    static HudLayout.Rect rect(LayerBox b, double factor) {
        int x = Mth.floor(b.left() * factor + 1e-3);
        int y = Mth.floor(b.top() * factor + 1e-3);
        return new HudLayout.Rect(x, y, Math.max(1, Mth.ceil(b.right() * factor - 1e-3) - x), Math.max(1, Mth.ceil(b.bottom() * factor - 1e-3) - y));
    }
}
