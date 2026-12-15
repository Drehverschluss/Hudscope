package com.drehverschluss.hudscope.client;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.hud.HudRenderer;
import com.drehverschluss.hudscope.hud.TemperatureRenderer;
import net.minecraft.client.gui.GuiGraphics;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Hudscope's place in the NeoForge HUD (phase 1 report section 2):
 * <ul>
 *     <li>own layer {@code hudscope:hud} above {@code minecraft:air_level}: after the replaced bars, below item name,
 *     effects, titles and chat;</li>
 *     <li>the ten replaced vanilla layers are wrapped ({@code wrapLayer}): while Hudscope is active the wrapper draws
 *     nothing, else it calls the original layer. Pre/Post events of these layers keep firing for other mods;</li>
 *     <li>{@code Gui.leftHeight/rightHeight} are set to the HUD height in {@code RenderGuiEvent.Pre}, so vanilla draws the
 *     item name and the action bar above the HUD (and mods that read the heights move along);</li>
 *     <li>layers of other mods whose content Hudscope draws itself ({@link HudSources#replacesLayer}) or that are listed in
 *     {@code hiddenLayers} are cancelled in {@code RenderGuiLayerEvent.Pre}.</li>
 *     <li>layers of other mods that keep state while they draw ({@link HudSources#drawnOffscreen}: Cold Sweat's body temperature)
 *     are cancelled and drawn by Hudscope off screen, and layers that would be under the HUD ({@link HudSources#liftedLayer}: Cold
 *     Sweat's food effects) are cancelled and drawn higher; both in their own pose push, so the pose stack stays balanced;</li>
 *     <li>vanilla's item name moves down again by what Cold Sweat's "Custom hotbar layout" lifts it.</li>
 * </ul>
 */
public final class LayerControl {
    public static final ResourceLocation HUD_LAYER = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "hud");

    /** The vanilla layers Hudscope replaces. Item name and action bar stay vanilla. */
    public static final List<ResourceLocation> REPLACED = List.of(VanillaGuiLayers.HOTBAR, VanillaGuiLayers.JUMP_METER,
            VanillaGuiLayers.EXPERIENCE_BAR, VanillaGuiLayers.PLAYER_HEALTH, VanillaGuiLayers.ARMOR_LEVEL, VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH, VanillaGuiLayers.AIR_LEVEL, VanillaGuiLayers.EXPERIENCE_LEVEL, VanillaGuiLayers.EFFECTS);

    private static volatile Set<ResourceLocation> hidden = Set.of();
    /** Layer ids seen in the first frame (all layers fire their events, also under F1). */
    private static final Set<ResourceLocation> SEEN = new LinkedHashSet<>();
    private static boolean firstFrameDone;
    private static final Set<ResourceLocation> WARNED = new HashSet<>();

    private LayerControl() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterGuiLayersEvent.class, LayerControl::registerLayers);
        NeoForge.EVENT_BUS.addListener(RenderGuiEvent.Pre.class, LayerControl::onGuiPre);
        // receiveCanceled: see every layer id, also those another mod cancels before us
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, true, RenderGuiLayerEvent.Pre.class, LayerControl::onLayerPre);
        NeoForge.EVENT_BUS.addListener(RenderGuiEvent.Post.class, LayerControl::onGuiPost);
        HudscopeConfig.onChange(() -> hidden = Set.copyOf(HudscopeConfig.hiddenLayers()));
        HudscopeConfig.onLoad(LayerControl::checkUnknownLayers);
    }

    /** Ids of all HUD layers; empty before the first frame in a world. */
    public static Set<ResourceLocation> knownLayers() {
        return firstFrameDone ? Set.copyOf(SEEN) : Set.of();
    }

    private static void registerLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, HUD_LAYER, (graphics, deltaTracker) -> {
            try {
                HudRenderer.render(graphics, deltaTracker);
            } catch (RuntimeException e) {
                Hud.fail(e);
            }
        });
        for (ResourceLocation id : REPLACED) {
            event.wrapLayer(id, original -> (graphics, deltaTracker) -> {
                if (!Hud.isActive()) {
                    original.render(graphics, deltaTracker);
                }
            });
        }
        event.wrapLayer(VanillaGuiLayers.SELECTED_ITEM_NAME, original -> (graphics, deltaTracker) -> {
            int down = Hud.isActive() ? TemperatureRenderer.itemNameShift() : 0;
            if (down == 0) {
                original.render(graphics, deltaTracker);
                return;
            }
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(0f, down, 0f);
                original.render(graphics, deltaTracker);
            } finally {
                graphics.pose().popPose();
            }
        });
        Constants.LOG.info("Hudscope: registered layer {} above {}, wrapped {} vanilla layers", HUD_LAYER, VanillaGuiLayers.AIR_LEVEL, REPLACED.size() + 1);
    }

    /** Runs after vanilla reset the heights to 39 and before any layer. */
    private static void onGuiPre(RenderGuiEvent.Pre event) {
        if (!Hud.isActive()) {
            return;
        }
        Gui gui = Minecraft.getInstance().gui;
        int height = Hud.textHeight();
        gui.leftHeight = Math.max(gui.leftHeight, height);
        gui.rightHeight = Math.max(gui.rightHeight, height);
    }

    private static void onLayerPre(RenderGuiLayerEvent.Pre event) {
        ResourceLocation id = event.getName();
        if (!firstFrameDone) {
            SEEN.add(id);
        }
        if (event.isCanceled() || !Hud.isActive()) {
            return;
        }
        if (HudSources.replacesLayer(id) || hidden.contains(id)) {
            event.setCanceled(true);
        } else if (HudSources.drawnOffscreen(id)) {
            event.setCanceled(true);
            drawMoved(event, OFFSCREEN, OFFSCREEN);
        } else if (HudSources.liftedLayer(id)) {
            GuiGraphics g = event.getGuiGraphics();
            int up = TemperatureRenderer.foodLift(g.guiWidth(), g.guiHeight());
            if (up > 0) {
                event.setCanceled(true);
                drawMoved(event, 0, -up);
            }
        }
    }

    /** Far outside every screen. */
    private static final float OFFSCREEN = -100_000f;

    /** Draws a cancelled layer moved by (x, y) GUI pixels; Pre/Post of it do not fire again (as for any cancelled layer). */
    private static void drawMoved(RenderGuiLayerEvent.Pre event, float x, float y) {
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        try {
            g.pose().translate(x, y, 0f);
            event.getLayer().render(g, event.getPartialTick());
        } finally {
            g.pose().popPose();
        }
    }

    private static void onGuiPost(RenderGuiEvent.Post event) {
        if (firstFrameDone) {
            return;
        }
        firstFrameDone = true;
        Constants.LOG.info("Hudscope: HUD layers in drawing order ({}): {}", SEEN.size(),
                String.join(", ", SEEN.stream().map(ResourceLocation::toString).toList()));
        checkUnknownLayers();
    }

    /** Ids in {@code hiddenLayers} that no installed mod registers: one warning per id per game session. */
    private static void checkUnknownLayers() {
        if (!firstFrameDone) {
            return;
        }
        for (ResourceLocation id : hidden) {
            if (!SEEN.contains(id) && WARNED.add(id)) {
                Constants.LOG.warn("Hudscope config {}: layers.hiddenLayers contains {}, but no installed mod registers a HUD layer with this id",
                        HudscopeConfig.SPEC.displayPath(), id);
            }
        }
    }
}
