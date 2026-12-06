package com.drehverschluss.hudscope;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * NeoForge entry point. It also runs on a dedicated server (where Hudscope does nothing), so it must never touch
 * client classes; everything client-side belongs in {@link HudscopeNeoForgeClient}.
 */
@Mod(Constants.MOD_ID)
public class HudscopeNeoForge {
    public HudscopeNeoForge(IEventBus modEventBus, ModContainer modContainer) {
    }
}
