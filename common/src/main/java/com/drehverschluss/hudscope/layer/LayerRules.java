package com.drehverschluss.hudscope.layer;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.platform.Services;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** Which HUD layers the player can move, hide and size in the layout editor. */
public final class LayerRules {
    /**
     * Not in the list, however they are drawn: the crosshair belongs into the middle, clicks into the chat would miss, the others cover the
     * screen or are tools for developers.
     */
    private static final Set<String> GAME = Set.of("crosshair", "chat", "camera_overlays", "sleep_overlay", "demo_overlay", "debug_overlay",
            "spectator_tooltip");
    /** Mods without a HUD layer, they draw after all of them and have a place in their own settings. */
    private static final List<String> OWN_SETTINGS = List.of("journeymap", "jade");

    private LayerRules() {}

    /** Hudscope looks where it is. */
    public static boolean watched(ResourceLocation id) {
        return !id.getNamespace().equals(Constants.MOD_ID)
                && !(id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) && GAME.contains(id.getPath()))
                // draw nothing (they remember a height or change the crosshair), or show something to developers only
                && !id.getPath().endsWith("_offset") && !id.getPath().contains("crosshair") && !id.getPath().contains("debug")
                && !ClientServices.HUD.replacedLayer(id) && !HudSources.replacesLayer(id) && !HudSources.drawnOffscreen(id);
    }

    /** The player changed something, or the list {@code hiddenLayers} hides it. */
    public static boolean changed(ResourceLocation id) {
        return !HudscopeConfig.layer(id).isNone() || HudscopeConfig.hiddenLayers().contains(id);
    }

    public static boolean hidden(ResourceLocation id) {
        return HudscopeConfig.layer(id).hidden() || HudscopeConfig.hiddenLayers().contains(id);
    }

    /** All layers for the list of the editor, those of the game first, then by the names of the mods. */
    public static List<ResourceLocation> movable() {
        List<ResourceLocation> ids = new ArrayList<>();
        for (ResourceLocation id : ClientServices.HUD.hudLayers()) {
            if (watched(id) && (!LayerSpots.wholeScreen(id) || changed(id))) {
                ids.add(id);
            }
        }
        ids.sort((a, b) -> {
            boolean game = a.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE);
            if (game != b.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
                return game ? -1 : 1;
            }
            int mods = LayerNames.mod(a).compareToIgnoreCase(LayerNames.mod(b));
            return mods != 0 ? mods : LayerNames.name(a).getString().compareToIgnoreCase(LayerNames.name(b).getString());
        });
        return ids;
    }

    /** Names of the installed mods that draw without a layer. */
    public static List<String> withoutLayer() {
        return OWN_SETTINGS.stream().filter(Services.PLATFORM::isModLoaded).map(Services.PLATFORM::getModName).toList();
    }
}
