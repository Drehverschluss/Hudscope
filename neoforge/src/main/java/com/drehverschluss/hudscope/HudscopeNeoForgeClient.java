package com.drehverschluss.hudscope;

import com.drehverschluss.hudscope.client.ClientCommands;
import com.drehverschluss.hudscope.client.LayerControl;
import com.drehverschluss.hudscope.client.PixelThemesPack;
import com.drehverschluss.hudscope.input.SkillKeys;
import com.drehverschluss.hudscope.layer.LayerSpots;
import com.drehverschluss.hudscope.platform.NeoForgeHudPlatform;
import com.drehverschluss.hudscope.platform.NeoForgeNetworkHelper;
import com.drehverschluss.hudscope.screen.ConfigScreen;
import com.drehverschluss.hudscope.server.ServerLink;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge client entry point. This class is never loaded on a dedicated server. */
@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class HudscopeNeoForgeClient {
    public HudscopeNeoForgeClient(IEventBus modEventBus, ModContainer modContainer) {
        HudscopeClient.init();
        LayerControl.register(modEventBus);
        NeoForgeHudPlatform.register(modEventBus);
        ClientCommands.register();
        NeoForgeNetworkHelper.client(ServerLink::rules, ServerLink::asked);
        PixelThemesPack.register(modEventBus);
        modEventBus.addListener(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener(
                (ResourceManagerReloadListener) HudscopeClient::onResourcesReloaded));
        // before all other mods, so they see what the slots press in the same tick
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, ClientTickEvent.Pre.class, event -> HudscopeClient.startTick());
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> HudscopeClient.tick());
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingOut.class, event -> {
            LayerSpots.save();
            ServerLink.clear();
        });
        // in case the last connection ended without the event above
        NeoForge.EVENT_BUS.addListener(ClientPlayerNetworkEvent.LoggingIn.class, event -> ServerLink.clear());
        modEventBus.addListener(RegisterKeyMappingsEvent.class, event -> {
            event.register(HudscopeClient.CONFIG_KEY);
            event.register(HudscopeClient.LAYOUT_KEY);
            event.register(HudscopeClient.BOOK_KEY);
            SkillKeys.mappings().forEach(event::register);
        });
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> new ConfigScreen(parent));
    }
}
