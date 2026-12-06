package com.drehverschluss.hudscope;

import com.drehverschluss.hudscope.client.ClientCommands;
import com.drehverschluss.hudscope.client.LayerControl;
import com.drehverschluss.hudscope.platform.NeoForgeHudPlatform;
import com.drehverschluss.hudscope.state.StateCollector;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.common.NeoForge;

/** NeoForge client entry point. This class is never loaded on a dedicated server. */
@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class HudscopeNeoForgeClient {
    public HudscopeNeoForgeClient(IEventBus modEventBus, ModContainer modContainer) {
        HudscopeClient.init();
        LayerControl.register(modEventBus);
        NeoForgeHudPlatform.register(modEventBus);
        ClientCommands.register();
        modEventBus.addListener(RegisterClientReloadListenersEvent.class, event -> event.registerReloadListener(
                (ResourceManagerReloadListener) manager -> HudscopeClient.onResourcesReloaded()));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> StateCollector.tick());
    }
}
