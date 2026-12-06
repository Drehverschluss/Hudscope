package com.drehverschluss.hudscope;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/** NeoForge client entry point. This class is never loaded on a dedicated server. */
@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class HudscopeNeoForgeClient {
    public HudscopeNeoForgeClient(IEventBus modEventBus, ModContainer modContainer) {
    }
}
