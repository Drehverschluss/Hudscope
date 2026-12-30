package com.drehverschluss.hudscope.client;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.layer.LayerBox;
import com.drehverschluss.hudscope.layer.LayerCapture;
import com.drehverschluss.hudscope.layer.LayerClip;
import com.drehverschluss.hudscope.layer.LayerPlacement;
import com.drehverschluss.hudscope.layer.LayerRules;
import com.drehverschluss.hudscope.layer.LayerShot;
import com.drehverschluss.hudscope.layer.LayerSpot;
import com.drehverschluss.hudscope.layer.LayerSpots;
import com.drehverschluss.hudscope.layer.LayerWatch;
import com.drehverschluss.hudscope.mixin.WindowAccessor;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/**
 * Draws a HUD layer elsewhere and in another size without calling it itself: the pose is changed before the first listener of its
 * {@code Pre} event and put back after the last one of {@code Post}, so everything other mods draw around the layer comes along (Enhanced Boss
 * Bars draws its bars in {@code Pre}). If somebody cancels the layer there is no {@code Post}; then the pose is put back before the next layer.
 * <p>
 * Also looks where the layers are drawn ({@link LayerCapture}), if {@link LayerWatch} wants to know.
 */
final class LayerMover {
    /** How much larger the screen is in the dry run that finds out what a layer hangs on. */
    private static final int GROWN = 1000;
    /** How much higher the bars of the game are in the one that finds out whether it follows them. */
    private static final int RAISED = 40;

    /** The layer being drawn. */
    private record Open(ResourceLocation id, PoseStack.Pose pose, Matrix4f matrix, Matrix3f normal, LayerPlacement.Shift shift, boolean own,
            int leftHeight, int rightHeight, int leftNow, int rightNow, boolean looked) {}

    private static Open open;
    /** This frame Hudscope looks where the layers are. */
    private static boolean looking;
    /** A dry run: the events come from here. */
    private static boolean inner;
    /** Layers that failed in a dry run; they get no other one. */
    private static final Set<ResourceLocation> FAILED = new HashSet<>();

    private LayerMover() {}

    static boolean inDryRun() {
        return inner;
    }

    static void startFrame(boolean look) {
        open = null;
        LayerClip.set(null);
        looking = look;
    }

    /** After the last layer; the game has taken back the pose already. */
    static void endFrame(GuiGraphics g) {
        if (open != null) {
            close(g);
        }
        looking = false;
    }

    /**
     * Before anything of the layer is drawn.
     *
     * @param p     what the player wants
     * @param other a move Hudscope itself wants if the player has none; null: none
     */
    static void begin(RenderGuiLayerEvent.Pre event, LayerPlacement p, LayerPlacement.Shift other) {
        GuiGraphics g = event.getGuiGraphics();
        ResourceLocation id = event.getName();
        Gui gui = Minecraft.getInstance().gui;
        if (p.pending()) {
            measure(g, event.getPartialTick(), id, event.getLayer(), gui.leftHeight, gui.rightHeight);
            p = LayerWatch.settle(id, p);
        }
        Window window = Minecraft.getInstance().getWindow();
        LayerPlacement.Shift own = LayerWatch.shift(id, p, window.getGuiScaledWidth(), window.getGuiScaledHeight(), window.getGuiScale());
        LayerPlacement.Shift shift = own != null ? own : other;
        boolean look = looking && LayerRules.watched(id);
        if (shift == null && !look) {
            return;
        }
        int left = gui.leftHeight;
        int right = gui.rightHeight;
        if (own != null && p.origin().leftHeight() != null) {
            // it follows the bars of the game: give it the heights it had where it was taken from, or it would jump with them
            gui.leftHeight = p.origin().leftHeight();
            gui.rightHeight = p.origin().rightHeight();
        }
        PoseStack.Pose pose = g.pose().last();
        open = new Open(id, pose, new Matrix4f(pose.pose()), new Matrix3f(pose.normal()), shift, own != null, left, right, gui.leftHeight, gui.rightHeight, look);
        if (look) {
            g.flush();
            LayerCapture.begin(false, LayerSpots.wantsPicture(id));
        }
        if (shift != null) {
            g.pose().translate(shift.x(), shift.y(), 0);
            if (shift.scale() != 1) {
                // the same in all axes, so items keep their light
                g.pose().scale((float) shift.scale(), (float) shift.scale(), (float) shift.scale());
            }
            LayerClip.set(shift);
        }
    }

    /** The last listener after the layer. */
    static void end(RenderGuiLayerEvent.Post event) {
        if (open == null || !open.id.equals(event.getName())) {
            return;
        }
        Open done = open;
        List<LayerBox> boxes = close(event.getGuiGraphics());
        if (done.looked && !boxes.isEmpty() && LayerSpots.unmeasured(done.id)) {
            measure(event.getGuiGraphics(), event.getPartialTick(), done.id, event.getLayer(), done.leftNow, done.rightNow);
            if (LayerSpots.unmeasured(done.id)) {
                Window window = Minecraft.getInstance().getWindow();
                LayerBox box = all(boxes);
                LayerSpots.measured(done.id, LayerSpot.guess((box.left() + box.right()) / 2, window.getGuiScaledWidth()),
                        LayerSpot.guess((box.top() + box.bottom()) / 2, window.getGuiScaledHeight()), false);
                look(done.id, boxes, List.of(), done.leftNow, done.rightNow);
            }
        }
    }

    /** Somebody cancelled the layer before this one, so {@link #end} never came. */
    static void cancelled(GuiGraphics g) {
        if (open == null) {
            return;
        }
        boolean moved = open.shift != null;
        close(g);
        if (moved) {
            // the game moved the changed pose forward for the next layer; that was put back as well
            g.pose().translate(0, 0, LayeredDraw.Z_SEPARATION);
        }
    }

    /** Puts everything back. @return where the layer was drawn, as its mod does it; empty: nothing, or nobody looked */
    private static List<LayerBox> close(GuiGraphics g) {
        Open o = open;
        open = null;
        LayerClip.set(null);
        List<LayerBox> boxes = List.of();
        List<LayerShot> shots = List.of();
        if (o.looked) {
            g.flush();
            boxes = LayerCapture.end();
            shots = LayerCapture.shots(boxes, o.shift);
        }
        if (o.shift != null) {
            // the entry itself, wherever a mod that takes or leaves one too many got the stack to
            o.pose.pose().set(o.matrix);
            o.pose.normal().set(o.normal);
        }
        if (o.own) {
            // a layer that is elsewhere takes no room at its old place
            Gui gui = Minecraft.getInstance().gui;
            gui.leftHeight = o.leftHeight;
            gui.rightHeight = o.rightHeight;
        }
        if (o.looked) {
            if (o.shift != null) {
                boxes = boxes.stream().map(o.shift::undo).toList();
            }
            if (!LayerSpots.unmeasured(o.id) || LayerSpots.spot(o.id) != null || boxes.isEmpty()) {
                look(o.id, boxes, shots, o.leftNow, o.rightNow);
            }
        }
        return boxes;
    }

    private static void look(ResourceLocation id, List<LayerBox> boxes, List<LayerShot> shots, int left, int right) {
        Window window = Minecraft.getInstance().getWindow();
        LayerWatch.look(id, boxes, shots, window.getGuiScaledWidth(), window.getGuiScaledHeight(), window.getGuiScale(), left, right);
    }

    // ------------------------------------------------------------------------------------------------ dry runs

    /**
     * What the layer hangs on: it is drawn again without a picture, once as it is, once for a much larger screen and once with higher bars.
     * Nothing happens while the layer shows nothing.
     */
    private static void measure(GuiGraphics g, DeltaTracker delta, ResourceLocation id, LayeredDraw.Layer layer, int left, int right) {
        Window window = Minecraft.getInstance().getWindow();
        int width = window.getGuiScaledWidth();
        int height = window.getGuiScaledHeight();
        List<LayerBox> now = dryRun(g, delta, id, layer, width, height, left, right);
        if (now.isEmpty()) {
            return;
        }
        LayerBox box = all(now);
        List<LayerBox> large = dryRun(g, delta, id, layer, width + GROWN, height + GROWN, left, right);
        double shareX;
        double shareY;
        if (large.isEmpty()) {
            shareX = LayerSpot.guess((box.left() + box.right()) / 2, width);
            shareY = LayerSpot.guess((box.top() + box.bottom()) / 2, height);
        } else {
            LayerBox then = all(large);
            shareX = LayerSpot.share(box.left(), box.right(), then.left(), then.right(), GROWN);
            shareY = LayerSpot.share(box.top(), box.bottom(), then.top(), then.bottom(), GROWN);
        }
        List<LayerBox> raised = dryRun(g, delta, id, layer, width, height, left + RAISED, right + RAISED);
        boolean follows = !raised.isEmpty() && Math.abs(all(raised).bottom() - box.bottom()) > RAISED / 2.0;
        LayerSpots.measured(id, shareX, shareY, follows);
        look(id, now, List.of(), left, right);
    }

    private static LayerBox all(List<LayerBox> boxes) {
        LayerBox all = boxes.getFirst();
        for (LayerBox box : boxes) {
            all = all.around(box);
        }
        return all;
    }

    /** Draws the layer with everything other mods add to it, but shows nothing. @return where it would be; empty: nothing, or it failed */
    private static List<LayerBox> dryRun(GuiGraphics g, DeltaTracker delta, ResourceLocation id, LayeredDraw.Layer layer, int width, int height, int left, int right) {
        if (FAILED.contains(id)) {
            return List.of();
        }
        Minecraft mc = Minecraft.getInstance();
        Window window = mc.getWindow();
        int realWidth = window.getGuiScaledWidth();
        int realHeight = window.getGuiScaledHeight();
        int realLeft = mc.gui.leftHeight;
        int realRight = mc.gui.rightHeight;
        g.flush();
        inner = true;
        LayerCapture.begin(true, false);
        g.pose().pushPose();
        try {
            size(window, width, height);
            mc.gui.leftHeight = left;
            mc.gui.rightHeight = right;
            if (!NeoForge.EVENT_BUS.post(new RenderGuiLayerEvent.Pre(g, delta, id, layer)).isCanceled()) {
                layer.render(g, delta);
                NeoForge.EVENT_BUS.post(new RenderGuiLayerEvent.Post(g, delta, id, layer));
            }
            g.flush();
        } catch (RuntimeException | LinkageError e) {
            FAILED.add(id);
            Constants.LOG.warn("Hudscope: the HUD layer {} cannot be measured, its place on other screen sizes is only guessed", id, e);
        } finally {
            g.pose().popPose();
            size(window, realWidth, realHeight);
            mc.gui.leftHeight = realLeft;
            mc.gui.rightHeight = realRight;
            inner = false;
        }
        return LayerCapture.end();
    }

    private static void size(Window window, int width, int height) {
        // the mixin config is optional
        if ((Object) window instanceof WindowAccessor accessor) {
            accessor.hudscope$setGuiScaledWidth(width);
            accessor.hudscope$setGuiScaledHeight(height);
        }
    }
}
