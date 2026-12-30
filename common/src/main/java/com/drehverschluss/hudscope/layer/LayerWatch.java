package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.layout.HudLayout;
import com.drehverschluss.hudscope.screen.ConfigScreen;
import com.drehverschluss.hudscope.screen.LayerListScreen;
import com.drehverschluss.hudscope.screen.LayoutEditorScreen;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;

/**
 * When Hudscope looks where the HUD layers are: in one frame a second, more often while the layout editor is open. A moved layer that grew
 * over the edge of the screen is pushed back in for as long as it needs that.
 */
public final class LayerWatch {
    private static final int TICKS = 20;
    private static final int TICKS_EDITOR = 3;
    private static final double[] NOTHING = {0, 0};

    private static int ticks;
    private static boolean due;
    private static final Map<ResourceLocation, double[]> KEPT_IN = new HashMap<>();

    private LayerWatch() {}

    public static void tick() {
        if (++ticks >= (HudLayout.editor() ? TICKS_EDITOR : TICKS)) {
            ticks = 0;
            due = true;
        }
    }

    /** Look in this frame? Asked once per frame. */
    public static boolean take() {
        boolean now = due;
        due = false;
        return now;
    }

    /** How to draw the layer now; null: as its mod does. */
    public static LayerPlacement.Shift shift(ResourceLocation id, LayerPlacement p, int width, int height, double gui) {
        LayerPlacement.Shift shift = p.shift(width, height, gui);
        if (shift == null) {
            return null;
        }
        double[] in = KEPT_IN.getOrDefault(id, NOTHING);
        return in == NOTHING ? shift : shift.by(Math.round(in[0] * gui) / gui, Math.round(in[1] * gui) / gui);
    }

    /** How far the layer is pushed back onto the screen, {x, y} in GUI pixels. */
    public static double[] keptIn(ResourceLocation id) {
        return KEPT_IN.getOrDefault(id, NOTHING).clone();
    }

    /**
     * What one look found.
     *
     * @param boxes where the mod draws the layer, not moved; empty: it did not draw
     * @param shots what was there, one for each box; empty: not recorded
     */
    public static void look(ResourceLocation id, List<LayerBox> boxes, List<LayerShot> shots, int width, int height, double gui, int leftHeight,
            int rightHeight) {
        LayerSpots.look(id, boxes, shots, width, height, leftHeight, rightHeight);
        LayerPlacement.Shift shift = HudscopeConfig.layer(id).shift(width, height, gui);
        if (shift == null || boxes.isEmpty()) {
            KEPT_IN.remove(id);
            return;
        }
        LayerBox all = boxes.getFirst();
        for (LayerBox box : boxes) {
            all = all.around(box);
        }
        double[] in = LayerPlacement.keepIn(shift.apply(all), all, width, height);
        if (in[0] == 0 && in[1] == 0) {
            KEPT_IN.remove(id);
        } else {
            KEPT_IN.put(id, in);
        }
    }

    /** A layer that got its place before anybody had seen it has shown up: from now on Hudscope knows where it comes from. */
    public static LayerPlacement settle(ResourceLocation id, LayerPlacement p) {
        LayerSpot spot = LayerSpots.spot(id);
        if (spot == null) {
            return p;
        }
        LayerPlacement settled = p.settled(spot);
        if (!HudscopeConfig.settle(id, settled)) {
            return settled;
        }
        // an open editor saves or puts back everything itself
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (!ownScreen(mc.screen)) {
                HudscopeConfig.save();
            }
        });
        return settled;
    }

    /** It saves or puts back the settings itself when it closes. */
    public static boolean ownScreen(Screen screen) {
        return screen instanceof LayoutEditorScreen || screen instanceof LayerListScreen || screen instanceof ConfigScreen;
    }
}
